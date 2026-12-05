#!/usr/bin/env python3
"""Pack an APK into a .cef package (CEF format v1).

A .cef file is a ZIP archive that carries the actual Android application
as the entry "payload.apk". Optionally other entries (e.g. meta.json)
can be added later without breaking the format.

Usage:
    python3 tools/make_cef.py app.apk [out.cef]
"""
import os
import sys
import zipfile


def main() -> None:
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)

    apk_path = sys.argv[1]
    cef_path = sys.argv[2] if len(sys.argv) > 2 else (
        os.path.splitext(apk_path)[0] + ".cef"
    )

    if not os.path.isfile(apk_path):
        print(f"error: file not found: {apk_path}", file=sys.stderr)
        sys.exit(1)

    with zipfile.ZipFile(cef_path, "w", zipfile.ZIP_DEFLATED) as z:
        z.write(apk_path, "payload.apk")

    print(f"OK: {apk_path} -> {cef_path} ({os.path.getsize(cef_path)} bytes)")


if __name__ == "__main__":
    main()