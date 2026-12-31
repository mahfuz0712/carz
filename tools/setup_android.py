#!/usr/bin/env python3
"""Puts Godot's Gradle template in place and adds AdMob to it.

    setup_android.py debug|release TEMPLATES_DIR

Debug always uses Google's public test IDs. Release reads ADMOB_APP_ID and
ADMOB_REWARDED_PRODUCTION_ID from the environment and refuses to build without them.
The IDs are never printed.
"""
import os, pathlib, re, shutil, sys, zipfile

SDK = 'com.google.android.gms:play-services-ads:25.4.0'
GOOGLE_TEST = 'ca-app-pub-3940256099942544'
TEST_APP_ID = GOOGLE_TEST + '~3347511713'
TEST_REWARDED_ID = GOOGLE_TEST + '/5224354917'

kind, templates = sys.argv[1], pathlib.Path(sys.argv[2])
root = pathlib.Path(__file__).resolve().parent.parent
android = root / 'game' / 'android'
build = android / 'build'

if kind == 'debug':
    app_id, unit_id = TEST_APP_ID, TEST_REWARDED_ID
else:
    app_id = os.environ.get('ADMOB_APP_ID', '').strip()
    unit_id = os.environ.get('ADMOB_REWARDED_PRODUCTION_ID', '').strip()
    for name, value, shape in (('ADMOB_APP_ID', app_id, r'ca-app-pub-\d{16}~\d+'),
                               ('ADMOB_REWARDED_PRODUCTION_ID', unit_id, r'ca-app-pub-\d{16}/\d+')):
        if not re.fullmatch(shape, value):
            sys.exit(f'setup_android: {name} is missing or not in the expected form')
        if value.startswith(GOOGLE_TEST):
            sys.exit(f'setup_android: {name} is a Google test ID; a release needs your own')

shutil.rmtree(android, ignore_errors=True)
build.mkdir(parents=True)
with zipfile.ZipFile(templates / 'android_source.zip') as source:
    for entry in source.infolist():
        source.extract(entry, build)
(build / 'gradlew').chmod(0o755)
(android / '.build_version').write_text((templates / 'version.txt').read_text().strip() + '\n')
(build / '.gdignore').write_text('')

package = build / 'src/main/java/com/mux/carz/ads'
package.mkdir(parents=True)
shutil.copy(root / 'android-plugin/CarzAds.java', package)
(package / 'CarzAdsConfig.java').write_text(
    'package com.mux.carz.ads;\n\n/** Written by tools/setup_android.py for this build. */\n'
    f'final class CarzAdsConfig {{\n    static final String REWARDED_UNIT_ID = "{unit_id}";\n}}\n')

manifest = build / 'src/main/AndroidManifest.xml'
entries = ('        <meta-data android:name="org.godotengine.plugin.v2.CarzAds" android:value="com.mux.carz.ads.CarzAds" />\n'
           f'        <meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="{app_id}" />\n\n'
           '    </application>')
text = manifest.read_text()
if text.count('    </application>') != 1:
    sys.exit('setup_android: the template manifest is not as expected')
manifest.write_text(text.replace('    </application>', entries))

with (build / 'build.gradle').open('a') as gradle:
    gradle.write(f'\ndependencies {{\n    implementation "{SDK}"\n}}\n')
print(f'setup_android: {kind} template ready with {SDK}')
