package com.karishka.apl.installer;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.TextView;

import java.io.File;

/**
 * Fullscreen runtime that runs an installed .apl application.
 * A .apl app is a self-contained HTML document, so it is rendered in a WebView.
 */
public class LaunchActivity extends Activity {

    public static final String EXTRA_APP_DIR = "app_dir";
    public static final String EXTRA_APP_NAME = "app_name";

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_launch);

        String dir = getIntent().getStringExtra(EXTRA_APP_DIR);
        String appName = getIntent().getStringExtra(EXTRA_APP_NAME);

        TextView title = findViewById(R.id.launchTitle);
        ImageButton close = findViewById(R.id.launchClose);
        web = findViewById(R.id.launchWeb);

        title.setText(appName != null ? appName : "");
        close.setOnClickListener(v -> finish());

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        if (Build.VERSION.SDK_INT < 30) {
            s.setAllowFileAccessFromFileURLs(true);
            s.setAllowUniversalAccessFromFileURLs(true);
        }
        web.setWebViewClient(new WebViewClient());

        if (dir != null) {
            File index = entryFile(new File(dir));
            if (index != null) {
                web.loadUrl("file://" + index.getAbsolutePath());
            } else {
                title.setText(R.string.error_read);
            }
        }
    }

    private File entryFile(File appDir) {
        File index = new File(appDir, "index.html");
        if (index.isFile()) {
            return index;
        }
        File appJson = new File(appDir, "app.json");
        if (appJson.isFile()) {
            String entry = null;
            try {
                org.json.JSONObject json = new org.json.JSONObject(
                        new String(java.nio.file.Files.readAllBytes(appJson.toPath()))); // API 26+
                entry = json.optString("entry", null);
            } catch (Exception ignored) {
            }
            if (entry != null && !entry.isEmpty()) {
                File candidate = new File(appDir, entry);
                if (candidate.isFile()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}