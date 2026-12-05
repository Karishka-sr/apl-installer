package com.karishka.cef.installer;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Main screen of the CEF installer. Mimics the system APK installer:
 * it shows the app icon, name, version and size, then installs the
 * .cef package through the system PackageInstaller.
 */
public class InstallActivity extends Activity {

    private static final String TAG = "CefInstaller";
    private static final String CEF_FILE = "package.cef";
    private static final String PAYLOAD_ENTRY = "payload.apk";

    private Uri sourceUri;
    private File apkFile;
    private String packageName;
    private String appLabel;
    private String versionName;
    private long apkSize;
    private Drawable appIcon;
    private boolean pendingInstallAfterPermission;

    private ProgressBar loading;
    private LinearLayout content;
    private TextView errorView;
    private ImageView iconView;
    private TextView titleView;
    private TextView metaView;
    private TextView rowVersion;
    private TextView rowSize;
    private Button installButton;
    private Button cancelButton;

    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_install);

        loading = findViewById(R.id.loading);
        content = findViewById(R.id.contentLayout);
        errorView = findViewById(R.id.error);
        iconView = findViewById(R.id.appIcon);
        titleView = findViewById(R.id.appName);
        metaView = findViewById(R.id.appMeta);
        rowVersion = findViewById(R.id.rowVersion);
        rowSize = findViewById(R.id.rowSize);
        installButton = findViewById(R.id.btnInstall);
        cancelButton = findViewById(R.id.btnCancel);

        cancelButton.setOnClickListener(v -> finish());
        installButton.setOnClickListener(v -> onInstallClicked());

        sourceUri = getIntent().getData();
        if (sourceUri == null) {
            showError(getString(R.string.error_no_file));
            return;
        }

        showLoading();
        new Thread(this::preparePackage, "cef-prepare").start();
    }

    private void preparePackage() {
        try {
            File cefFile = copyToCache(sourceUri);
            apkFile = extractPayloadApk(cefFile);
            apkSize = apkFile.length();
            PackageInfo pi = parseApk(apkFile.getAbsolutePath());
            if (pi == null) {
                throw new IOException(getString(R.string.error_not_cef));
            }
            packageName = pi.packageName;
            versionName = pi.versionName != null ? pi.versionName : "?";
            appLabel = String.valueOf(pi.applicationInfo.loadLabel(getPackageManager()));
            appIcon = pi.applicationInfo.loadIcon(getPackageManager());
        } catch (Exception e) {
            Log.e(TAG, "prepare failed", e);
            main.post(() -> showError(e.getMessage() != null ? e.getMessage() : getString(R.string.error_read)));
            return;
        }
        main.post(this::showContent);
    }

    /**
     * A .cef package is a ZIP archive that carries the real Android app as
     * "payload.apk". For robustness we also accept a bare (renamed) APK.
     */
    private File extractPayloadApk(File cefFile) throws IOException {
        File payload = new File(getCacheDir(), PAYLOAD_ENTRY);
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(cefFile)) {
            java.util.zip.ZipEntry entry = zip.getEntry(PAYLOAD_ENTRY);
            if (entry != null) {
                try (InputStream in = zip.getInputStream(entry);
                     OutputStream os = new FileOutputStream(payload)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        os.write(buf, 0, n);
                    }
                }
                return payload;
            }
        } catch (IOException ignored) {
            // not a zip archive -> fall back to treating the .cef as an APK
        }
        return cefFile;
    }

    private PackageInfo parseApk(String path) {
        PackageManager pm = getPackageManager();
        PackageInfo pi = pm.getPackageArchiveInfo(path, 0);
        if (pi != null && pi.applicationInfo != null) {
            pi.applicationInfo.sourceDir = path;
            pi.applicationInfo.publicSourceDir = path;
        }
        return pi;
    }

    private File copyToCache(Uri uri) throws IOException {
        File out = new File(getCacheDir(), CEF_FILE);
        InputStream in;
        if ("file".equals(uri.getScheme())) {
            in = new FileInputStream(new File(uri.getPath()));
        } else {
            in = getContentResolver().openInputStream(uri);
        }
        try (InputStream input = in;
             OutputStream os = new FileOutputStream(out)) {
            if (input == null) {
                throw new IOException(getString(R.string.error_read));
            }
            byte[] buf = new byte[8192];
            int n;
            while ((n = input.read(buf)) != -1) {
                os.write(buf, 0, n);
            }
        }
        return out;
    }

    private void showLoading() {
        loading.setVisibility(View.VISIBLE);
        content.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        installButton.setEnabled(false);
    }

    private void showContent() {
        loading.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
        iconView.setImageDrawable(appIcon != null ? appIcon : getDrawable(R.drawable.ic_default_app));
        titleView.setText(appLabel);
        metaView.setText(getString(R.string.version_of, versionName));
        rowVersion.setText(versionName);
        rowSize.setText(formatSize(apkSize));
        installButton.setEnabled(true);
    }

    private void showError(String message) {
        loading.setVisibility(View.GONE);
        content.setVisibility(View.GONE);
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
        installButton.setVisibility(View.GONE);
        cancelButton.setText(R.string.done);
    }

    private void onInstallClicked() {
        if (apkFile == null || !apkFile.exists()) {
            showError(getString(R.string.error_read));
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            pendingInstallAfterPermission = true;
            Toast.makeText(this, R.string.toast_allow_install, Toast.LENGTH_LONG).show();
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                settings.setData(Uri.parse("package:" + getPackageName()));
                startActivity(settings);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
            }
            return;
        }
        install();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingInstallAfterPermission && getPackageManager().canRequestPackageInstalls()) {
            pendingInstallAfterPermission = false;
            install();
        }
    }

    private void install() {
        installButton.setEnabled(false);
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        if (packageName != null) {
            params.setAppPackageName(packageName);
        }
        PackageInstaller installer = getPackageManager().getPackageInstaller();
        try {
            int sessionId = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(sessionId);
            try (OutputStream out = session.openWrite("base.apk", 0, apkSize);
                 InputStream in = new FileInputStream(apkFile)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
                session.fsync(out);
            }
            Intent done = new Intent(this, InstallReceiver.class);
            done.setAction(InstallReceiver.ACTION_RESULT);
            PendingIntent pi = PendingIntent.getBroadcast(this, 1, done,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(pi.getIntentSender());
            finish();
        } catch (Exception e) {
            Log.e(TAG, "install failed", e);
            Toast.makeText(this, getString(R.string.toast_install_start_failed, e.getMessage()),
                    Toast.LENGTH_LONG).show();
            installButton.setEnabled(true);
        }
    }

    private static String formatSize(long bytes) {
        NumberFormat nf = NumberFormat.getInstance(Locale.US);
        nf.setMaximumFractionDigits(1);
        if (bytes >= 1024L * 1024L) {
            return nf.format(bytes / (1024.0 * 1024.0)) + " МБ";
        }
        if (bytes >= 1024L) {
            return nf.format(bytes / 1024.0) + " КБ";
        }
        return bytes + " Б";
    }
}