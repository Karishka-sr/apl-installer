package com.karishka.apl.installer;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Final screen shown after the APL app is installed (or failed).
 */
public class ResultActivity extends Activity {

    public static final String EXTRA_OK = "ok";
    public static final String EXTRA_MESSAGE = "message";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        boolean ok = getIntent().getBooleanExtra(EXTRA_OK, false);
        String message = getIntent().getStringExtra(EXTRA_MESSAGE);

        ImageView icon = findViewById(R.id.resultIcon);
        TextView title = findViewById(R.id.resultTitle);
        TextView subtitle = findViewById(R.id.resultSubtitle);
        Button done = findViewById(R.id.btnDone);

        if (ok) {
            icon.setImageDrawable(getDrawable(R.drawable.ic_result_ok));
            title.setText(R.string.installed);
        } else {
            icon.setImageDrawable(getDrawable(R.drawable.ic_result_fail));
            title.setText(R.string.install_failed);
        }

        if (message != null && !message.isEmpty()) {
            subtitle.setVisibility(View.VISIBLE);
            subtitle.setText(message);
        } else {
            subtitle.setVisibility(View.GONE);
        }

        done.setOnClickListener(v -> finish());
    }
}