package net.wastu.cleancopy

import android.os.Build
import android.os.UserManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PrivateSpaceTestControl {
    @Test fun changeQuietMode() {
        val args = InstrumentationRegistry.getArguments()
        val serial = args.getString("private_profile_serial")?.toLongOrNull() ?: -1
        assumeTrue(serial >= 0 && Build.VERSION.SDK_INT >= 35)
        if (Build.VERSION.SDK_INT < 35) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val manager = instrumentation.targetContext.getSystemService(UserManager::class.java)
        instrumentation.uiAutomation.adoptShellPermissionIdentity(
            "android.permission.MANAGE_USERS", "android.permission.INTERACT_ACROSS_USERS_FULL"
        )
        try {
            val profile = checkNotNull(manager.getUserForSerialNumber(serial))
            assertTrue(manager.requestQuietModeEnabled(args.getString("quiet") == "true", profile))
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }
}
