#!/usr/bin/env python3
"""Gives a Godot APK the game's own launcher icons (the same resources the older app shipped).

    brand_apk.py apktool.jar input.apk output.apk

Godot puts bitmap layers in its adaptive icon, which some launchers (EMUI) then draw unmasked,
and it sets no round icon. The output still needs to be aligned and signed.
"""
import pathlib, re, shutil, subprocess, sys, tempfile

jar, source, target = sys.argv[1:4]
icons = pathlib.Path(__file__).resolve().parent.parent / 'android-res'
with tempfile.TemporaryDirectory() as work:
    out = pathlib.Path(work) / 'apk'
    subprocess.run(['java', '-jar', jar, 'd', '--no-src', '-q', '-o', str(out), source], check=True)
    for folder in icons.glob('mipmap-*'):
        shutil.copytree(folder, out / 'res' / folder.name, dirs_exist_ok=True)
    for name in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        xml = out / 'res/mipmap-anydpi-v26' / name
        xml.write_text(xml.read_text().replace('@color/icon_background', '@color/carz_icon_background'))
    # themed_icon is an export-time template with no file in the APK; aapt cannot rebuild the entry.
    for xml, pattern in ((out / 'res/values-anydpi-v26/mipmaps.xml', r'[ \t]*<item type="mipmap" name="themed_icon">.*?</item>\n'),
                         (out / 'res/values/public.xml', r'[ \t]*<public type="mipmap" name="themed_icon"[^>]*/>\n')):
        if xml.exists():
            xml.write_text(re.sub(pattern, '', xml.read_text()))
    colors = out / 'res/values/colors.xml'
    colors.write_text(colors.read_text().replace(
        '</resources>', '    <color name="carz_icon_background">#ff0b1020</color>\n</resources>'))
    manifest = out / 'AndroidManifest.xml'
    text, count = re.subn(r'android:icon="@mipmap/icon"',
                          'android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round"',
                          manifest.read_text())
    if count != 1:
        sys.exit('brand_apk: the manifest icon was not where expected')
    manifest.write_text(text)
    subprocess.run(['java', '-jar', jar, 'b', '-q', '-o', target, str(out)], check=True)
