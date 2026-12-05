package com.karishka.apl.installer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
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
 * Main screen of the APL installer. Mimics the system APK installer:
 * it shows the app name, format and size, then copies the .apl file into
 * the folder of installed APL applications.
 */
public class InstallActivity extends Activity {

    private static final String TAG = "AplInstaller";
    private static final String TEMP_FILE = "pending.apl";
    private static final String APPS_DIR = "apl-apps";
    private static final String APL_EXT = ".apl";

    private Uri sourceUri;
    private File tempFile;
    private String displayName;
    private long fileSize;

    private ProgressBar loading;
    private LinearLayout content;
    private TextView errorView;
    private ImageView iconView;
    private TextView titleView;
    private TextView metaView;
    private TextView rowApp;
    private TextView rowFormat;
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
        rowApp = findViewById(R.id.rowApp);
        rowFormat = findViewById(R.id.rowVersion);
        rowSize = findViewById(R.id.rowSize);
        installButton = findViewById(R.id.btnInstall);
        cancelButton = findViewById(R.id.btnCancel);

        cancelButton.setOnClickListener(v -> finish());
        installButton.setOnClickListener(v -> install());

        sourceUri = getIntent().getData();
        if (sourceUri == null) {
            showError(getString(R.string.error_no_file));
            return;
        }

        showLoading();
        new Thread(this::preparePackage, "apl-prepare").start();
    }

    private void preparePackage() {
        try {
            tempFile = copyToCache(sourceUri);
            fileSize = tempFile.length();
            String rawName = queryDisplayName(sourceUri);
            if (!isAplRawName(rawName)) {
                main.post(() -> showError(getString(R.string.error_not_apl)));
                return;
            }
            displayName = stripExtension(rawName);
        } catch (Exception e) {
            Log.e(TAG, "prepare failed", e);
            main.post(() -> showError(getString(R.string.error_read)));
            return;
        }
        main.post(this::showContent);
    }

    private boolean isAplRawName(String name) {
        return name != null && name.toLowerCase(Locale.US).endsWith(APL_EXT);
    }

    private File copyToCache(Uri uri) throws IOException {
        File out = new File(getCacheDir(), TEMP_FILE);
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

    private String queryDisplayName(Uri uri) {
        String name = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        name = c.getString(idx);
                    }
                }
            } catch (Exception ignored) {
                // fall through to path-based name
            }
        }
        if (name == null || name.isEmpty()) {
            String path = uri.getPath();
            if (path != null) {
                int slash = path.lastIndexOf('/');
                if (slash >= 0 && slash < path.length() - 1) {
                    name = path.substring(slash + 1);
                }
            }
        }
        return name;
    }

    private String stripExtension(String name) {
        if (name != null && name.toLowerCase(Locale.US).endsWith(APL_EXT)) {
            return name.substring(0, name.length() - APL_EXT.length());
        }
        return name;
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
        iconView.setImageDrawable(getDrawable(R.drawable.ic_default_app));
        titleView.setText(displayName);
        metaView.setText(getString(R.string.meta_format));
        rowApp.setText(displayName);
        rowFormat.setText(R.string.format_name);
        rowSize.setText(formatSize(fileSize));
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

    private void install() {
        if (tempFile == null || !tempFile.exists()) {
            showError(getString(R.string.error_read));
            return;
        }
        installButton.setEnabled(false);
        new Thread(() -> {
            try {
                File target = copyToAppsDir(tempFile);
                main.post(() -> {
                    Intent result = new Intent(this, ResultActivity.class);
                    result.putExtra(ResultActivity.EXTRA_OK, true);
                    result.putExtra(ResultActivity.EXTRA_MESSAGE,
                            getString(R.string.installed_sub, target.getAbsolutePath()));
                    startActivity(result);
                    finish();
                });
            } catch (Exception e) {
                Log.e(TAG, "install failed", e);
                main.post(() -> {
                    Toast.makeText(this,
                            getString(R.string.error_install, e.getMessage()),
                            Toast.LENGTH_LONG).show();
                    installButton.setEnabled(true);
                });
            }
        }, "apl-install").start();
    }

    private File copyToAppsDir(File source) throws IOException {
        File appsDir = new File(getExternalFilesDir(null), APPS_DIR);
        if (!appsDir.exists() && !appsDir.mkdirs()) {
            throw new IOException(getString(R.string.error_mkdir));
        }
        File dest = uniqueFile(appsDir, displayName + APL_EXT);
        try (InputStream in = new FileInputStream(source);
             OutputStream os = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                os.write(buf, 0, n);
            }
        }
        return dest;
    }

    private File uniqueFile(File dir, String fileName) {
        File f = new File(dir, fileName);
        if (!f.exists()) {
            return f;
        }
        String base = fileName.substring(0, fileName.length() - APL_EXT.length());
        for (int i = 2; ; i++) {
            File candidate = new File(dir, base + " (" + i + ")" + APL_EXT);
            if (!candidate.exists()) {
                return candidate;
            }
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
