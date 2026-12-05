#!/usr/bin/env python3
"""Build an APL application.

An .apl file is a plain UTF-8 text file: a self-contained HTML application
(HTML + inline CSS/JS). The <head> carries application metadata as <meta> tags:

    <meta name="apl:name"    content="My App">
    <meta name="apl:version" content="1.0">
    <meta name="apl:icon"    content="data:image/png;base64,...">  # optional

Apps can be written directly in JS/HTML or compiled to JS from Kotlin
(Kotlin/JS), TypeScript, etc. via their own build files.

Usage:
  python3 tools/make_apl.py --src app_dir out.apl   # index.html + manifest.json
  python3 tools/make_apl.py --demo demo.apl          # build the demo game
  python3 tools/make_apl.py --list app.apl           # print app info
"""
import argparse
import base64
import json
import os
import re
import struct
import zlib

MANIFEST = "manifest.json"
INDEX = "index.html"
UTF8_BOM = b"\xef\xbb\xbf"


def make_png_bytes(rgb=(107, 119, 255), size=192):
    def chunk(typ, data):
        c = typ + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)
    row = b"\x00" + bytes(rgb) * size
    idat = zlib.compress(row * size)
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", idat)
            + chunk(b"IEND", b""))


def _meta(name, content):
    content = content.replace("&", "&amp;").replace('"', "&quot;")
    return f'<meta name="apl:{name}" content="{content}">'


def inject_meta(html, name, version, icon_data_uri=None):
    meta = [_meta("name", name), _meta("version", version)]
    if icon_data_uri:
        meta.append(_meta("icon", icon_data_uri))
    block = "\n".join(meta)
    head_end = re.search(r"</head>", html, re.IGNORECASE)
    if head_end:
        return html[:head_end.start()] + block + "\n" + html[head_end.start():]
    # no <head>: wrap the whole document
    return ("<!DOCTYPE html>\n<html><head>"
            + block
            + "</head><body>" + html + "</body></html>")


def build(src_dir, out_path):
    index_path = os.path.join(src_dir, INDEX)
    manifest_path = os.path.join(src_dir, MANIFEST)
    if not os.path.isfile(index_path):
        raise SystemExit(f"error: {INDEX} not found in {src_dir}")
    if not os.path.isfile(manifest_path):
        raise SystemExit(f"error: {MANIFEST} not found in {src_dir}")

    with open(index_path, "rb") as f:
        html = f.read().decode("utf-8")
    if html.startswith(UTF8_BOM.decode("utf-8")):
        html = html[len(UTF8_BOM.decode("utf-8")):]

    with open(manifest_path, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    icon_data_uri = None
    icon = manifest.get("icon")
    if icon:
        icon_data_uri = "data:image/png;base64," + base64.b64encode(
            make_png_bytes(icon["rgb"], icon.get("size", 192))).decode("ascii")

    body = inject_meta(html, manifest["name"], manifest.get("version", "1.0"),
                       icon_data_uri)
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(body)
    print(f"OK: {out_path} ({os.path.getsize(out_path)} bytes, text/UTF-8)")


def list_package(path):
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        text = f.read(4096)
    print(f"APL text file, {os.path.getsize(path)} bytes")
    for m in re.finditer(r'<meta\s+name="apl:([a-z0-9_-]+)"\s+content="([^"]*)"',
                         text, re.IGNORECASE):
        key, value = m.group(1), m.group(2)
        if key == "icon":
            value = value[:32] + "..." + "(base64)" if len(value) > 32 else value
        print(f"  {key}: {value}")
    title = re.search(r"<title>(.*?)</title>", text, re.IGNORECASE | re.DOTALL)
    if title:
        print(f"  title: {title.group(1).strip()}")


DEMO_HTML = """<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
<title>Демо APL</title>
<style>
  body { margin:0; font-family:system-ui,sans-serif; color:#e8e8ff;
         background:radial-gradient(circle at 50% 30%, #2a2f66, #14162e);
         min-height:100vh; display:flex; flex-direction:column; align-items:center;
         justify-content:center; text-align:center; }
  h1 { font-size:26px; margin:0 0 8px; }
  p  { margin:4px 0; opacity:.8; }
  #score { font-size:52px; font-weight:800; margin:18px 0; color:#ffd166; }
  button { font-size:20px; padding:12px 28px; border:0; border-radius:40px;
           background:#6b77ff; color:#fff; box-shadow:0 6px 18px #0008; }
  canvas { border-radius:16px; margin-top:18px; box-shadow:0 8px 24px #000a; }
</style>
</head>
<body>
  <h1>Демо APL</h1>
  <p>Простое .apl-приложение. Нажимай кнопку и лови мячик!</p>
  <div id="score">0</div>
  <button onclick="catchBall()">Ловить!</button>
  <canvas id="cv" width="260" height="180"></canvas>
  <script>
    var score = 0, scoreEl = document.getElementById('score');
    var cv = document.getElementById('cv'), ctx = cv.getContext('2d');
    var x = 130, y = 90, r = 18, vx = 3, vy = 2.4, hit = 0;
    function tick() {
      x += vx; y += vy;
      if (x < r || x > cv.width - r) vx = -vx;
      if (y < r || y > cv.height - r) vy = -vy;
      hit -= 0.05; if (hit < 0) hit = 0;
      ctx.clearRect(0, 0, cv.width, cv.height);
      ctx.fillStyle = '#6b77ff';
      ctx.beginPath(); ctx.arc(x, y, r + hit * 8, 0, 7); ctx.fill();
      ctx.fillStyle = '#ffd166';
      ctx.beginPath(); ctx.arc(x, y, r * 0.45, 0, 7); ctx.fill();
      requestAnimationFrame(tick);
    }
    function catchBall() {
      var dx = x - 130, dy = y - 90;
      if (dx * dx + dy * dy < 90 * 90) { score += 1; hit = 1; vx *= 1.06; vy *= 1.06; }
      scoreEl.textContent = score;
    }
    tick();
  </script>
</body>
</html>
"""


def make_demo(out_path):
    src = out_path + ".d"
    os.makedirs(src, exist_ok=True)
    manifest = {
        "name": "Демо APL",
        "version": "1.0",
        "icon": {"rgb": [107, 119, 255], "size": 192},
    }
    with open(os.path.join(src, MANIFEST), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2)
    with open(os.path.join(src, INDEX), "w", encoding="utf-8") as f:
        f.write(DEMO_HTML)
    build(src, out_path)


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--src", nargs=2, metavar=("DIR", "OUT"),
                    help="build an app from DIR (index.html + manifest.json) into OUT")
    ap.add_argument("--demo", metavar="OUT", help="build the demo game into OUT")
    ap.add_argument("--list", metavar="APL", help="print the contents of an .apl file")
    args = ap.parse_args()

    if args.list:
        list_package(args.list)
    elif args.demo:
        make_demo(args.demo)
    elif args.src:
        build(args.src[0], args.src[1])
    else:
        ap.print_help()
        raise SystemExit(1)


if __name__ == "__main__":
    main()