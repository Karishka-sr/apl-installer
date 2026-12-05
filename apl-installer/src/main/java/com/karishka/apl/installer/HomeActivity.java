package com.karishka.apl.installer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;

/**
 * Library / launcher of installed APL applications.
 */
public class HomeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        setContentView(root);

        root.addView(header("Мои приложения"));

        File appsDir = AppsStorage.appsDir(this);
        File[] dirs = appsDir.exists() ? appsDir.listFiles(File::isDirectory) : null;
        boolean any = false;
        if (dirs != null) {
            for (File dir : dirs) {
                File appJson = new File(dir, "app.json");
                if (!appJson.isFile()) {
                    continue;
                }
                try {
                    JSONObject json = new JSONObject(readUtf8(appJson));
                    String name = json.optString("name", dir.getName());
                    String version = json.optString("version", "");
                    Bitmap icon = AppsStorage.loadIcon(dir);
                    root.addView(appRow(name, version, icon, dir));
                    any = true;
                } catch (Exception ignored) {
                    // skip malformed app dir
                }
            }
        }
        if (!any) {
            android.widget.TextView empty = new android.widget.TextView(this);
            empty.setText("Пока нет установленных приложений.\nОткройте файл .apl, чтобы установить.");
            empty.setGravity(Gravity.CENTER);
            empty.setTextSize(16);
            empty.setTextColor(Color.rgb(90, 90, 100));
            empty.setPadding(32, 90, 32, 16);
            root.addView(empty);
        }
    }

    private android.widget.TextView header(String text) {
        android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(text);
        tv.setTextSize(22);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Color.WHITE);
        tv.setBackgroundColor(Color.rgb(68, 76, 168));
        tv.setPadding(20, 22, 20, 22);
        return tv;
    }

    private View appRow(String name, String version, Bitmap icon, File dir) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(16, 12, 16, 12);
        row.setBackgroundResource(R.drawable.bg_card);

        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(128, 128);
        lp.rightMargin = 20;
        iv.setLayoutParams(lp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (icon != null) {
            iv.setImageBitmap(icon);
        } else {
            iv.setImageResource(R.drawable.ic_default_app);
        }

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        android.widget.TextView nameTv = new android.widget.TextView(this);
        nameTv.setText(name);
        nameTv.setTextSize(17);
        nameTv.setTextColor(Color.rgb(30, 30, 40));
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);

        android.widget.TextView metaTv = new android.widget.TextView(this);
        metaTv.setText(getString(R.string.version_of, version == null ? "1.0" : version));
        metaTv.setTextSize(13);
        metaTv.setTextColor(Color.rgb(110, 110, 120));

        textCol.addView(nameTv);
        textCol.addView(metaTv);
        row.addView(iv);
        row.addView(textCol);

        row.setOnClickListener(v -> {
            Intent launch = new Intent(HomeActivity.this, LaunchActivity.class);
            launch.putExtra(LaunchActivity.EXTRA_APP_DIR, dir.getAbsolutePath());
            launch.putExtra(LaunchActivity.EXTRA_APP_NAME, name);
            startActivity(launch);
        });
        return row;
    }

    private static String readUtf8(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        }
    }
}