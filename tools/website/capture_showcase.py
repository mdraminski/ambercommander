#!/usr/bin/env python3
"""Regenerate the seven website captures on macOS.

Requires the packaged build/AmberCommander.app (JDK 21 runtime with javac).
Run from anywhere: python3 tools/website/capture_showcase.py
Launches a separate application with temporary settings and sample files.
No personal preferences are read or modified. Closes itself after capture.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import os
import argparse

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--only-quick-view', action='store_true', help='Replace only the Quick View screenshot')
options = parser.parse_args()

REPO = Path(__file__).resolve().parents[2]
os.chdir(REPO)
# Keep sample files until the child application has finished rendering.
session = tempfile.TemporaryDirectory(prefix="AmberDemo-", dir="/tmp")
session_root = Path(session.name)
root=session_root/'AmberCommander Showcase'; work=root/'Workspace'; art=root/'Gallery'
work.mkdir(parents=True,exist_ok=True); art.mkdir(exist_ok=True)
for name,size in [('01 Photography',1800000),('02 Design assets',1200000),('03 Documents',700000),('04 Source code',360000),('05 Archive',140000),('06 Empty folder',0)]:
 p=work/name;p.mkdir(exist_ok=True)
 if size: (p/'sample-data.bin').write_bytes(bytes(size))
(work/'README.md').write_text('''# A clearer view of your files\n\nAmberCommander brings your everyday file tools into one place.\n\n## Made for a two-panel workflow\n\n- Preview Markdown, images and PDFs with **Quick View**.\n- Find large folders with **Calc folder sizes**.\n- Browse artwork in **Thumbnails** view.\n- Keep an eye on disk space, JVM memory and the clock.\n\n## Your workspace, your way\n\nChoose **Amber Dark** or **Amber Light**, then pair it with the\n**AmberFlat** or **AmberColor** scalable icon set.\n\n```sh\n./gradlew run\n```\n\nBuilt on muCommander. Inspired by trolCommander.\n''')
(work/'project.json').write_text('{\n  "name": "AmberCommander",\n  "version": "0.2.0"\n}\n')
(work/'release-notes.txt').write_text('AmberCommander 0.2.0 — macOS, Windows and Linux\n')
colors=[('#162d44','#edb96d','#db7747'),('#e3d3b6','#b66d40','#543d3a'),('#193d41','#82b0a1','#d8be77'),('#383045','#b79cbf','#f3ac72'),('#dde6eb','#7696a2','#dfaf76'),('#182635','#517a97','#efc879'),('#e5d6c1','#b38970','#425c58'),('#2e3544','#9d8b91','#e5bba0')]
for i,(bg,fg,sun) in enumerate(colors):
 svg=f'''<svg xmlns="http://www.w3.org/2000/svg" width="900" height="650" viewBox="0 0 900 650"><rect width="900" height="650" fill="{bg}"/><circle cx="650" cy="180" r="85" fill="{sun}"/><path d="M0 500 240 160 500 500 700 300 900 520V650H0Z" fill="{fg}"/><path d="m0 580 330-230 260 210 310-140v230H0Z" fill="{bg}" opacity=".55"/><text x="45" y="70" fill="{sun}" font-family="sans-serif" font-size="25" letter-spacing="7">BALTIC / {i+1:02}</text></svg>'''
 (art/f'Baltic landscape {i+1:02}.svg').write_text(svg)
shutil.copy('branding/ambercommander.png',art/'AmberCommander.png')
app = REPO / 'build/AmberCommander.app/Contents/app'
runtime = REPO / 'build/AmberCommander.app/Contents/runtime/Contents/Home/bin'
if not (runtime / 'javac').is_file():
    raise SystemExit('Build the macOS app with a full JDK 21 runtime first; see README.md.')
classes = session_root / 'classes'
classes.mkdir()
subprocess.run([str(runtime/'javac'), '-cp', str(app/'mods/*'), '-d', str(classes),
                str(REPO/'tools/website/CaptureShowcase.java')], check=True)
manifest = session_root/'MANIFEST.MF'
manifest.write_text('Manifest-Version: 1.0\nPremain-Class: CaptureShowcase\n\n')
agent = session_root/'capture.jar'
subprocess.run([str(runtime/'jar'), 'cfm', str(agent), str(manifest),
                '-C', str(classes), '.'], check=True)
output = REPO/'docs/assets/screenshots'
output.mkdir(parents=True, exist_ok=True)
preferences = session_root/'preferences'
preferences.mkdir()
(preferences/'preferences.xml').write_text(
    '<prefs><theme><type>predefined</type><path>Amber Dark</path></theme>'
    '<check_for_updates_on_startup>false</check_for_updates_on_startup></prefs>')
args = [str(runtime/'java'), f'-javaagent:{agent}={output}',
        f'-Damber.showcase.root={root}',
        f'-Damber.showcase.quickViewOnly={str(options.only_quick_view).lower()}']
for line in (app/'AmberCommander.cfg').read_text().splitlines():
    if line.startswith('java-options='):
        args.append(line.split('=',1)[1].replace('$APPDIR', str(app)))
args += ['-m', 'org.mucommander/com.mucommander.main.muCommander',
         '--preferences', str(session_root/'preferences')]
try:
    subprocess.run(args, check=True, timeout=90)
finally:
    session.cleanup()
print(f'Captured {"Quick View" if options.only_quick_view else "seven views"} in {output}')
