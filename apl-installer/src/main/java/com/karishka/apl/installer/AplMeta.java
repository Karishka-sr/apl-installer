package com.karishka.apl.installer;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Metadata parsed from a text .apl application file.
 *
 * An .apl file is a self-contained HTML document (UTF-8). Its &lt;head&gt;
 * carries application metadata as meta tags:
 *
 *   &lt;meta name="apl:name"    content="My App"&gt;
 *   &lt;meta name="apl:version" content="1.0"&gt;
 *   &lt;meta name="apl:icon"    content="data:image/png;base64,..."&gt;
 */
public final class AplMeta {

    private static final Pattern META = Pattern.compile(
            "<meta\\s+name=\"apl:([a-z0-9_-]+)\"\\s+content=\"([^\"]*)\"",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TAG = Pattern.compile(
            "<(!doctype\\s+html|html|head|body)[\\s>]", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE = Pattern.compile(
            "<title>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    public final String name;
    public final String version;
    public final byte[] iconPng;
    public final String html;

    private AplMeta(String name, String version, byte[] iconPng, String html) {
        this.name = name;
        this.version = version;
        this.iconPng = iconPng;
        this.html = html;
    }

    /** @return null when the file is not a text HTML .apl application. */
    public static AplMeta parse(File file) throws IOException {
        String html = readUtf8(file);
        if (!HTML_TAG.matcher(html).find()) {
            return null;
        }

        String name = null;
        String version = null;
        byte[] iconPng = null;
        Matcher m = META.matcher(html);
        while (m.find()) {
            String key = m.group(1).toLowerCase();
            String value = m.group(2);
            if ("name".equals(key) && name == null) {
                name = value.trim();
            } else if ("version".equals(key)) {
                version = value.trim();
            } else if ("icon".equals(key) && iconPng == null) {
                iconPng = decodeIcon(value);
            }
        }

        if (name == null) {
            Matcher t = TITLE.matcher(html);
            name = t.find() ? t.group(1).trim() : null;
        }

        return new AplMeta(name, version, iconPng, html);
    }

    private static byte[] decodeIcon(String dataUri) {
        if (dataUri == null) {
            return null;
        }
        String lower = dataUri.toLowerCase();
        int comma = dataUri.indexOf(',');
        if (comma < 0
                || !lower.startsWith("data:image/")
                || !lower.substring(0, comma).contains("base64")) {
            return null;
        }
        try {
            return Base64.decode(dataUri.substring(comma + 1), Base64.DEFAULT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String readUtf8(File file) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}