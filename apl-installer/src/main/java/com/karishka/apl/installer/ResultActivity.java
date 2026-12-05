package com.karishka.apl.installer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Final screen shown after the APL app is installed (or failed).
 */
public class ResultActivity extends Activity {

    public static final String EXTRA_OK = "ok";
    public static final String EXTRA_MESSAGE = "message";
    public static final String EXTRA_APP_DIR = "app_dir";
    public static final String EXTRA_APP_NAME = "app_name";
    public static final String EXTRA_VERSION = "version";
    public static final String EXTRA_ICON = "icon";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        boolean ok = getIntent().getBooleanExtra(EXTRA_OK, false);
        String appDir = getIntent().getStringExtra(EXTRA_APP_DIR);
        String appName = getIntent().getStringExtra(EXTRA_APP_NAME);
        String version = getIntent().getStringExtra(EXTRA_VERSION);
        byte[] icon = getIntent().getByteArrayExtra(EXTRA_ICON);
        String message = getIntent().getStringExtra(EXTRA_MESSAGE);

        ImageView resultIcon = findViewById(R.id.resultIcon);
        TextView title = findViewById(R.id.resultTitle);
        TextView subtitle = findViewById(R.id.resultSubtitle);
        Button open = findViewById(R.id.btnOpen);
        Button done = findViewById(R.id.btnDone);

        if (ok) {
            Drawable appIcon = null;
            if (icon != null) {
                Bitmap bmp = BitmapFactory.decodeByteArray(icon, 0, icon.length);
                if (bmp != null) {
                    appIcon = new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
                }
            }
            resultIcon.setImageDrawable(appIcon != null ? appIcon
                    : getDrawable(R.drawable.ic_result_ok));
            title.setText(R.string.installed);
            subtitle.setText(getString(R.string.installed_sub, appName));
            open.setVisibility(View.VISIBLE);
            open.setText(R.string.open);
            open.setOnClickListener(v -> launch(appDir, appName));

            if (version != null && !version.isEmpty()) {
                subtitle.setText(getString(R.string.installed_sub,
                        appName + "\n" + getString(R.string.version_of, version)));
            }
        } else {
            resultIcon.setImageDrawable(getDrawable(R.drawable.ic_result_fail));
            title.setText(R.string.install_failed);
            subtitle.setText(message != null ? message : "");
            open.setVisibility(View.GONE);
        }

        done.setOnClickListener(v -> finish());
    }

    private void launch(String appDir, String appName) {
        if (appDir == null) {
            Toast.makeText(this, R.string.error_read, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, LaunchActivity.class);
        intent.putExtra(LaunchActivity.EXTRA_APP_DIR, appDir);
        intent.putExtra(LaunchActivity.EXTRA_APP_NAME, appName);
        startActivity(intent);
        finish();
    }
}