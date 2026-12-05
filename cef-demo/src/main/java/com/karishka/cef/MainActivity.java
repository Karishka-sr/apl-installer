package com.karishka.cef;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        WebView web = findViewById(R.id.web);
        web.setVerticalScrollBarEnabled(true);
        web.loadUrl("file:///android_asset/index.html");
    }
}