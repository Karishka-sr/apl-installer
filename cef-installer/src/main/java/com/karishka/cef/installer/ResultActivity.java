package com.karishka.cef.installer;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Final screen shown after the install finishes: success, cancelled or failed.
 * Offers "Open" when the app was installed.
 */
public class ResultActivity extends Activity {

    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_MESSAGE = "message";
    public static final String EXTRA_PACKAGE = "package";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        int status = getIntent().getIntExtra(EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String pkg = getIntent().getStringExtra(EXTRA_PACKAGE);
        String message = getIntent().getStringExtra(EXTRA_MESSAGE);

        ImageView icon = findViewById(R.id.resultIcon);
        TextView title = findViewById(R.id.resultTitle);
        TextView subtitle = findViewById(R.id.resultSubtitle);
        Button open = findViewById(R.id.btnOpen);
        Button done = findViewById(R.id.btnDone);

        boolean success = status == PackageInstaller.STATUS_SUCCESS;
        if (success) {
            icon.setImageDrawable(getDrawable(R.drawable.ic_result_ok));
            title.setText(R.string.installed);
            subtitle.setVisibility(View.GONE);
        } else {
            icon.setImageDrawable(getDrawable(R.drawable.ic_result_fail));
            if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                title.setText(R.string.install_cancelled);
            } else {
                title.setText(R.string.install_failed);
            }
            if (message != null && !message.isEmpty()) {
                subtitle.setVisibility(View.VISIBLE);
                subtitle.setText(message);
            } else {
                subtitle.setVisibility(View.GONE);
            }
        }

        open.setVisibility(success ? View.VISIBLE : View.GONE);
        open.setOnClickListener(v -> {
            try {
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    startActivity(launch);
                }
            } catch (Exception ignored) {
            }
        });
        done.setOnClickListener(v -> finish());
    }
}