#!/usr/bin/env python3
"""Run profile integration checks on a disposable Android 16 emulator."""

import argparse
import os
from pathlib import Path
import re
import shlex
import subprocess
import time
from xml.etree import ElementTree


ROOT = Path(__file__).resolve().parents[1]
REPORTS = ROOT / "app/build/reports/profile-tests"
APP = "net.wastu.cleancopy.debug"
NAMESPACE = "net.wastu.cleancopy"
TEST_APP = APP + ".test"
RUNNER = TEST_APP + "/androidx.test.runner.AndroidJUnitRunner"
CLIPBOARD_EXTRA = NAMESPACE + ".extra.DEBUG_CLIPBOARD_URI"
FIXTURE = ROOT / "app/src/androidTest/assets/rotated-with-audio.mp4"


class Emulator:
    def __init__(self, serial):
        self.serial = serial
        self.profiles = []

    def adb(self, *args, data=None, timeout=25):
        result = subprocess.run(
            ["adb", "-s", self.serial, *map(str, args)], input=data, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, timeout=timeout
        )
        if result.returncode:
            raise subprocess.CalledProcessError(result.returncode, result.args, output=result.stdout,
                                                stderr=result.stdout.decode(errors="replace"))
        return result.stdout

    def shell(self, *args, data=None, timeout=25):
        return self.adb("shell", "-T", shlex.join(list(map(str, args))), data=data, timeout=timeout).decode()

    def start(self, user, activity, *extras, package=APP):
        return self.shell("am", "start", "--user", user, "--activity-multiple-task",
                          "-n", f"{package}/{NAMESPACE}.{activity}", *extras)

    def create(self, user_type, name, parent=None):
        args = ["pm", "create-user", "--user-type", "android.os.usertype." + user_type]
        if parent is not None:
            args += ["--profileOf", parent]
        output = self.shell(*args, name)
        match = re.search(r"created user id (\d+)", output)
        if match is None:
            raise AssertionError(output)
        user = int(match[1])
        self.profiles.append(user)
        self.shell("am", "start-user", "-w", user, timeout=55)
        for package in (APP, TEST_APP):
            self.shell("cmd", "package", "install-existing", "--user", user, package)
        return user

    def fixture(self, user, name):
        self.shell("run-as", APP, "--user", user, "mkdir", "-p", "cache/fixtures")
        path = shlex.quote("cache/fixtures/" + name)
        self.shell("run-as", APP, "--user", user, "sh", "-c", f"cat > {path}", data=FIXTURE.read_bytes())
        return f"content://{APP}.fileprovider/fixtures/{name}"

    def seed(self, user, uri):
        self.start(user, "clipboard.DebugSeedClipboardActivity", "--es", CLIPBOARD_EXTRA, uri)

    def log_lines(self, tag, message):
        output = self.adb("logcat", "-d", "-s", tag + ":I").decode()
        return [line for line in output.splitlines() if message in line]

    def expect_log(self, old, tag, message):
        def new_line():
            # Old entries can rotate out of the buffer, so only a line not seen before counts.
            lines = [line for line in self.log_lines(tag, message) if line not in old]
            return lines[-1] if lines else None
        return self.wait(new_line, f"new {tag} event")

    def clipboard(self, user):
        tag = "CleanCopyClipboardCheck"
        message = "Clipboard items="
        old = self.log_lines(tag, message)
        self.start(user, "clipboard.DebugClipboardActivity")
        return self.expect_log(old, tag, message).split(message, 1)[1]

    def policy(self, work, blocked):
        tag = "CleanCopyProfilePolicy"
        message = f"Work clipboard export blocked={str(blocked).lower()}"
        old = self.log_lines(tag, message)
        self.start(work, "ProfilePolicyActivity", "--ez", "block_clipboard_export", str(blocked).lower(), package=TEST_APP)
        self.expect_log(old, tag, message)

    def instrument(self, user, report, *args):
        output = self.shell("am", "instrument", "--user", user, "-w", "-r", *args, RUNNER, timeout=240)
        (REPORTS / f"{report}.txt").write_text(output)
        match = re.search(r"OK \(\d+ tests?\)", output)
        if not match or "FAILURES!!!" in output:
            raise AssertionError(f"{report} failed:\n{output[-6500:]}")
        print(f"{report}: {match[0]}", flush=True)

    def resumed(self):
        return next((line for line in self.shell("dumpsys", "activity", "activities").splitlines()
                     if "topResumedActivity=" in line), "")

    def nodes(self):
        path = "/data/local/tmp/cleancopy-profile-window.xml"
        try:
            output = self.shell("uiautomator", "dump", path, timeout=12)
            if "dumped" in output:
                return list(ElementTree.fromstring(self.shell("cat", path)).iter("node"))
        except (subprocess.SubprocessError, ElementTree.ParseError):
            pass
        return []

    @staticmethod
    def wait(condition, description, timeout=30):
        end = time.monotonic() + timeout
        while time.monotonic() < end:
            found = condition()
            if found:
                return found
            time.sleep(0.25)
        raise AssertionError(f"Timed out waiting for {description}")

    def find(self, *labels):
        return next((node.attrib for node in self.nodes()
                     if node.get("text") in labels or node.get("content-desc") in labels), None)

    def tap(self, *labels):
        node = self.wait(lambda: self.find(*labels), str(labels))
        left, top, right, bottom = map(int, re.findall(r"\d+", node["bounds"]))
        self.shell("input", "tap", (left + right) // 2, (top + bottom) // 2)

    def open_share(self, source, uri):
        self.start(source, "clipboard.DebugSeedClipboardActivity", "--es", CLIPBOARD_EXTRA, uri,
                   "--es", "profile_test_action", "share")
        self.wait(lambda: "ChooserActivity" in self.resumed(), "Android Sharesheet")

    def results(self, user):
        output = self.shell("run-as", APP, "--user", user, "sh", "-c",
                            "find cache/media-sessions -name result.json 2>/dev/null || true")
        return set(output.splitlines())

    def accept_share(self, destination, tab):
        existing = self.results(destination)
        self.tap(tab, f"{tab} view")
        size = self.shell("wm", "size").strip().splitlines()[-1]
        width, height = map(int, re.search(r"(\d+)x(\d+)", size).groups())
        for _ in range(3):
            if self.find("Clean Media") is not None:
                break
            self.shell("input", "swipe", width // 2, height * 3 // 4, width // 2, height // 5, 400)
        self.tap("Clean Media")
        self.wait(lambda: self.results(destination) - existing, f"a result in user {destination}")
        self.shell("input", "keyevent", "KEYCODE_BACK")

    def seed_download(self, user, uri, name):
        tag = "CleanCopyProfileFixture"
        message = f"Download ready {name}"
        old = self.log_lines(tag, message)
        self.start(user, "clipboard.DebugSeedClipboardActivity", "--es", CLIPBOARD_EXTRA, uri,
                   "--es", "profile_test_action", "download", "--es", "profile_test_name", name)
        self.expect_log(old, tag, message)

    def pick_document(self, source, tab, name):
        existing = self.results(source)
        # DocumentsUI caches the profile list in its process. Tests create new profiles after boot.
        self.shell("am", "force-stop", "--user", source, "com.google.android.documentsui")
        self.start(source, "MainActivity")
        self.tap("Photos & videos")
        self.wait(lambda: "documentsui" in self.resumed().lower(), "Android file picker")
        self.tap(tab, f"{tab} view")
        self.tap(name)
        self.wait(lambda: self.results(source) - existing, f"a picked result in user {source}")
        self.shell("input", "keyevent", "KEYCODE_BACK")

    def quiet(self, user, enabled):
        record = self.shell("dumpsys", "user")
        serial = re.search(rf"UserInfo\{{{user}:.*?serialNo=(\d+)", record)[1]
        self.instrument(0, "private-lock" if enabled else "private-unlock",
                        "-e", "class", NAMESPACE + ".PrivateSpaceTestControl",
                        "-e", "private_profile_serial", serial, "-e", "quiet", str(enabled).lower())


def run(emulator):
    if emulator.shell("getprop", "ro.kernel.qemu").strip() != "1":
        raise SystemExit("Use a disposable emulator for profile tests")
    if int(emulator.shell("getprop", "ro.build.version.sdk")) < 35:
        raise SystemExit("The profile suite needs Android 15 or newer")

    emulator.adb("install", "--user", 0, "-r", ROOT / "app/build/outputs/apk/debug/app-debug.apk")
    emulator.adb("install", "--user", 0, "-r", "-t", ROOT / "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
    work = emulator.create("profile.MANAGED", "CleanCopy Work", parent=0)
    emulator.shell("dpm", "set-profile-owner", "--user", work, f"{TEST_APP}/{NAMESPACE}.ProfilePolicyActivity$Admin")
    private = emulator.create("profile.PRIVATE", "CleanCopy Private", parent=0)
    emulator.policy(work, blocked=False)

    personal_uri = emulator.fixture(0, "personal-fixture.mp4")
    work_uri = emulator.fixture(work, "work-fixture.mp4")
    emulator.seed(0, personal_uri)
    def readable(person, qualifier, name):
        clip = emulator.clipboard(person)
        return qualifier in clip and name in clip and "readable=true" in clip

    emulator.wait(lambda: readable(work, "0@", "personal-fixture.mp4"), "personal clipboard in work")
    emulator.seed(work, work_uri)
    emulator.wait(lambda: readable(0, f"{work}@", "work-fixture.mp4"), "work clipboard in Personal")

    emulator.open_share(work, work_uri)
    emulator.accept_share(0, "Personal")
    emulator.open_share(0, personal_uri)
    emulator.accept_share(work, "Work")
    emulator.open_share(0, personal_uri)
    emulator.accept_share(private, "Private")

    emulator.seed_download(0, personal_uri, "personal-download.mp4")
    emulator.seed_download(work, work_uri, "work-download.mp4")
    emulator.pick_document(0, "Work", "work-download.mp4")
    emulator.pick_document(work, "Personal", "personal-download.mp4")
    print("Managed-profile Sharesheet and document picker verified in both directions", flush=True)

    emulator.quiet(private, enabled=True)
    emulator.open_share(0, personal_uri)
    if emulator.find("Private", "Private view") is not None:
        raise AssertionError("Locked Private Space appeared in the Sharesheet")
    emulator.shell("input", "keyevent", "KEYCODE_BACK")
    emulator.quiet(private, enabled=False)

    emulator.policy(work, blocked=True)
    blocked_uri = emulator.fixture(work, "blocked-work-fixture.mp4")
    emulator.seed(work, blocked_uri)
    if "blocked-work-fixture.mp4" not in emulator.clipboard(work):
        raise AssertionError("The work file was not copied in its own profile")
    if "blocked-work-fixture.mp4" in emulator.clipboard(0):
        raise AssertionError("The work clipboard crossed a blocked profile boundary")
    emulator.seed(0, personal_uri)
    if "readable=true" not in emulator.clipboard(work):
        raise AssertionError("Work could not read an allowed Personal clipboard grant")
    print("Both managed-profile clipboard directions and blocked export verified", flush=True)

    for user, name in [(work, "work"), (private, "private")]:
        emulator.instrument(user, name, "-e", "notClass", NAMESPACE + ".PrivateSpaceTestControl")

    secondary = emulator.create("full.SECONDARY", "CleanCopy Secondary")
    emulator.shell("am", "switch-user", secondary)
    emulator.wait(lambda: emulator.shell("am", "get-current-user").strip() == str(secondary), "secondary user")
    emulator.wait(lambda: "u" + str(secondary) in emulator.resumed(), "foreground secondary user")
    emulator.shell("wm", "dismiss-keyguard")
    if emulator.clipboard(secondary):
        raise AssertionError("The secondary user inherited another profile’s clipboard")
    emulator.instrument(secondary, "secondary", "-e", "notClass", NAMESPACE + ".PrivateSpaceTestControl")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL", "emulator-5554"))
    args = parser.parse_args()
    REPORTS.mkdir(parents=True, exist_ok=True)
    emulator = Emulator(args.serial)
    try:
        run(emulator)
    except Exception:
        (REPORTS / "failure.png").write_bytes(emulator.adb("exec-out", "screencap", "-p"))
        print(emulator.resumed(), flush=True)
        raise
    finally:
        if emulator.profiles:
            emulator.shell("am", "switch-user", 0)
            emulator.wait(lambda: emulator.shell("am", "get-current-user").strip() == "0", "return to Personal")
            for user in reversed(emulator.profiles):
                try:
                    emulator.shell("pm", "remove-user", "--wait", user, timeout=55)
                except subprocess.SubprocessError as error:
                    print(f"Could not remove user {user}: {error}", flush=True)


if __name__ == "__main__":
    main()
