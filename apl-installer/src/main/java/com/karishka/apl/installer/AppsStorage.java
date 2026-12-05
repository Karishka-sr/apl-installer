package com.karishka.apl.installer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/** Storage helpers for installed APL applications (app-private files dir). */
final class AppsStorage {

    private static final String APPS_DIR = "apps";
    private static final String APP_JSON = "app.json";
    private static final String ICON_PNG = "icon.png";
    private static final String INDEX_HTML = "index.html";

    private AppsStorage() {
    }

    static File appsDir(Context context) {
        return new File(context.getFilesDir(), APPS_DIR);
    }

    static File appDir(Context context, String appId) {
        return new File(appsDir(context), appId);
    }

    static File appJson(File appDir) {
        return new File(appDir, APP_JSON);
    }

    static File iconFile(File appDir) {
        return new File(appDir, ICON_PNG);
    }

    static File entryFile(File appDir) {
        return new File(appDir, INDEX_HTML);
    }

    static String slug(String name) {
        String s = name.toLowerCase(Locale.US).replaceAll("[^a-z0-9_]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        return s.isEmpty() ? "app" : s;
    }

    static Bitmap loadIcon(File appDir) {
        byte[] png = readAll(iconFile(appDir));
        if (png == null) {
            return null;
        }
        return BitmapFactory.decodeByteArray(png, 0, png.length);
    }

    static void saveIcon(File appDir, byte[] png) throws IOException {
        if (png == null || png.length == 0) {
            return;
        }
        try (FileOutputStream out = new FileOutputStream(iconFile(appDir))) {
            out.write(png);
        }
    }

    static void writeFile(File file, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(data);
        }
    }

    private static byte[] readAll(File file) {
        if (!file.isFile()) {
            return null;
        }
        byte[] data = new byte[(int) file.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            int off = 0;
            int n;
            while (off < data.length && (n = in.read(data, off, data.length - off)) != -1) {
                off += n;
            }
            return data;
        } catch (IOException e) {
            return null;
        }
    }
}