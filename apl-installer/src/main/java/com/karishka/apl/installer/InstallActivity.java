package com.karishka.apl.installer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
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

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Install screen. Shows the .apl app info (icon, name, version, size) and,
 * on confirm, REALLY installs it: the app is written into the installed-apps
 * store and appears in "Мои приложения" where it can be launched.
 */
public class InstallActivity extends Activity {

    private static final String TAG = "AplInstaller";
    private static final String TEMP_FILE = "pending.html";
    private static final String APL_EXT = ".apl";

    private Uri sourceUri;
    private File tempFile;
    private AplMeta meta;
    private String displayName;
    private long fileSize;

    private ProgressBar loading;
    private LinearLayout content;
    private TextView errorView;
    private ImageView iconView;
    private TextView titleView;
    private TextView metaView;
    private TextView rowApp;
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
        rowApp = findViewById(R.id.rowApp);
        rowVersion = findViewById(R.id.rowVersion);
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
            AplMeta parsed = AplMeta.parse(tempFile);
            if (parsed == null) {
                main.post(() -> showError(getString(R.string.error_not_apl)));
                return;
            }
            String rawName = queryDisplayName(sourceUri);
            boolean hasAplName = parsed.name != null && !parsed.name.isEmpty();
            boolean endsWithApl = rawName != null
                    && rawName.toLowerCase(Locale.US).endsWith(APL_EXT);
            if (!(hasAplName || endsWithApl)) {
                main.post(() -> showError(getString(R.string.error_not_apl)));
                return;
            }
            meta = parsed;
            displayName = hasAplName ? parsed.name : stripExtension(rawName);
        } catch (Exception e) {
            Log.e(TAG, "prepare failed", e);
            main.post(() -> showError(getString(R.string.error_read)));
            return;
        }
        main.post(this::showContent);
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

        Drawable icon = null;
        if (meta.iconPng != null) {
            Bitmap bmp = BitmapFactory.decodeByteArray(meta.iconPng, 0, meta.iconPng.length);
            if (bmp != null) {
                icon = new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
            }
        }
        iconView.setImageDrawable(icon != null ? icon : getDrawable(R.drawable.ic_default_app));

        String version = meta.version != null ? meta.version : "1.0";
        titleView.setText(displayName);
        metaView.setText(getString(R.string.version_of, version));
        rowApp.setText(displayName);
        rowVersion.setText(version);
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
        if (tempFile == null || !tempFile.exists() || meta == null) {
            showError(getString(R.string.error_read));
            return;
        }
        installButton.setEnabled(false);
        new Thread(() -> {
            try {
                File appDir = installToStore(meta, displayName);
                main.post(() -> {
                    Intent result = new Intent(this, ResultActivity.class);
                    result.putExtra(ResultActivity.EXTRA_OK, true);
                    result.putExtra(ResultActivity.EXTRA_APP_DIR, appDir.getAbsolutePath());
                    result.putExtra(ResultActivity.EXTRA_APP_NAME, displayName);
                    result.putExtra(ResultActivity.EXTRA_VERSION,
                            meta.version != null ? meta.version : "1.0");
                    result.putExtra(ResultActivity.EXTRA_ICON, meta.iconPng);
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

    private File installToStore(AplMeta meta, String name) throws IOException {
        String id = AppsStorage.slug(name);
        File appDir = AppsStorage.appDir(this, id);
        if (appDir.exists()) {
            deleteRecursive(appDir);
        }
        if (!appDir.mkdirs()) {
            throw new IOException(getString(R.string.error_mkdir));
        }

        AppsStorage.writeFile(AppsStorage.entryFile(appDir),
                meta.html.getBytes(StandardCharsets.UTF_8));
        AppsStorage.saveIcon(appDir, meta.iconPng);

        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("name", name);
            json.put("version", meta.version != null ? meta.version : "1.0");
            json.put("entry", "index.html");
        } catch (org.json.JSONException e) {
            throw new IOException(e);
        }
        AppsStorage.writeFile(AppsStorage.appJson(appDir),
                json.toString().getBytes(StandardCharsets.UTF_8));
        return appDir;
    }

    private static void deleteRecursive(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursive(child);
            }
        }
        f.delete();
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