package com.karishka.cef.installer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/**
 * Receives the system callback after the user confirms the install
 * (or cancels it) and forwards the outcome to {@link ResultActivity}.
 */
public class InstallReceiver extends BroadcastReceiver {

    public static final String ACTION_RESULT = "com.karishka.cef.installer.INSTALL_RESULT";

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME);
        String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

        Intent result = new Intent(context, ResultActivity.class);
        result.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        result.putExtra(ResultActivity.EXTRA_STATUS, status);
        result.putExtra(ResultActivity.EXTRA_MESSAGE, message);
        result.putExtra(ResultActivity.EXTRA_PACKAGE, pkg);
        context.startActivity(result);
    }
}