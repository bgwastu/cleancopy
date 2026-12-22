package net.wastu.cleancopy;

import android.app.Activity;
import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.UserManager;
import android.util.Log;

/** Configures the disposable managed profile in the host-side Android test. */
public final class ProfilePolicyActivity extends Activity {
    public static final class Admin extends DeviceAdminReceiver {}

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        DevicePolicyManager policy = getSystemService(DevicePolicyManager.class);
        ComponentName admin = new ComponentName(this, Admin.class);
        IntentFilter share = new IntentFilter();
        share.addAction(Intent.ACTION_SEND);
        share.addAction(Intent.ACTION_SEND_MULTIPLE);
        share.addCategory(Intent.CATEGORY_DEFAULT);
        IntentFilter documents = new IntentFilter();
        documents.addAction(Intent.ACTION_OPEN_DOCUMENT);
        documents.addCategory(Intent.CATEGORY_DEFAULT);
        documents.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            share.addDataType("video/*");
            share.addDataType("image/*");
            documents.addDataType("*/*");
        } catch (IntentFilter.MalformedMimeTypeException impossible) {
            throw new AssertionError(impossible);
        }
        int directions = DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            | DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED;
        policy.clearCrossProfileIntentFilters(admin);
        policy.addCrossProfileIntentFilter(admin, share, directions);
        policy.addCrossProfileIntentFilter(admin, documents, directions);
        boolean blockClipboard = getIntent().getBooleanExtra("block_clipboard_export", false);
        if (blockClipboard) {
            policy.addUserRestriction(admin, UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE);
        } else {
            policy.clearUserRestriction(admin, UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE);
        }
        Log.i("CleanCopyProfilePolicy", "Work clipboard export blocked=" + blockClipboard);
        finish();
    }
}
