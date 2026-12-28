#!/usr/bin/env python3
"""Regenerate the website gallery on macOS.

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
import struct
import zlib

parser = argparse.ArgumentParser(description=__doc__)
scope = parser.add_mutually_exclusive_group()
scope.add_argument('--only-quick-view', action='store_true', help='Replace only the Quick View screenshot')
scope.add_argument('--only-syntax-colors', action='store_true', help='Replace only the text viewer showcase')
scope.add_argument('--only-disk-usage', action='store_true', help='Replace only the Disk Usage Analyzer showcase')
parser.add_argument('--app', type=Path, help='Path to a packaged AmberCommander.app')
parser.add_argument('--output', type=Path, help='Write captures to a separate directory for review')
options = parser.parse_args()
app_bundle = options.app.resolve() if options.app else None
capture_output = options.output.resolve() if options.output else None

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
(work/'project.json').write_text('{\n  "name": "AmberCommander",\n  "version": "0.3.0"\n}\n')
(work/'release-notes.txt').write_text('AmberCommander 0.3.0 — macOS, Windows and Linux\n')
for name in ('invoice-january.txt', 'invoice-february.txt', 'invoice-march.txt', 'inventory.txt', 'invite.txt', 'meeting-notes.txt'):
    (work / name).write_text('Synthetic showcase document.\n')
(work / 'WorkspaceConfig.java').write_text("""// Example workspace settings
public record WorkspaceConfig(String name, boolean quickView) {
    private static final int PANEL_COUNT = 2;

    public static WorkspaceConfig defaults() {
        return new WorkspaceConfig("Amber Dark", true);
    }

    public String summary() {
        return name + " · " + PANEL_COUNT + " panels";
    }
}
""")
(work / 'sample-notes.txt').write_text("""BALTIC SHOWCASE
Three folders to review
  Photography    1.7 MB
  Design assets   1.1 MB
  Documents       683 KB

Deliverables: a thumbnail gallery, a preview, and a size breakdown.
""")
(work / 'gallery_demo.py').write_text("""from pathlib import Path

def gallery_images(folder: Path) -> list[Path]:
    formats = {".png", ".jpg", ".svg"}
    return sorted(item for item in folder.iterdir()
                  if item.suffix.lower() in formats)

for image in gallery_images(Path("Gallery")):
    print(image.name)
""")
shutil.copy('branding/ambercommander.png', work / 'Baltic preview.png')
operations = root / 'Operations'
operations.mkdir()
(root / 'Destination').mkdir()
for index in range(1, 31):
    (operations / f'copy-{index}.bin').write_bytes(bytes(128 * 1024))
    (operations / f'delete-{index}.bin').write_bytes(bytes(1024))

colors=[('#162d44','#edb96d','#db7747'),('#e3d3b6','#b66d40','#543d3a'),('#193d41','#82b0a1','#d8be77'),('#383045','#b79cbf','#f3ac72'),('#dde6eb','#7696a2','#dfaf76'),('#182635','#517a97','#efc879'),('#e5d6c1','#b38970','#425c58'),('#2e3544','#9d8b91','#e5bba0')]
for i,(bg,fg,sun) in enumerate(colors):
 svg=f'''<svg xmlns="http://www.w3.org/2000/svg" width="900" height="650" viewBox="0 0 900 650"><rect width="900" height="650" fill="{bg}"/><circle cx="650" cy="180" r="85" fill="{sun}"/><path d="M0 500 240 160 500 500 700 300 900 520V650H0Z" fill="{fg}"/><path d="m0 580 330-230 260 210 310-140v230H0Z" fill="{bg}" opacity=".55"/><text x="45" y="70" fill="{sun}" font-family="sans-serif" font-size="25" letter-spacing="7">BALTIC / {i+1:02}</text></svg>'''
 (art/f'Baltic landscape {i+1:02}.svg').write_text(svg)
shutil.copy('branding/ambercommander.png',art/'AmberCommander.png')
# Use real allocated space with a predictable hierarchy for the analyzer demo.
if options.only_disk_usage or not (options.only_quick_view or options.only_syntax_colors):
    scan_root = root / 'Studio Projects'
    for folder, size in (
        ('Photography/RAW/Coast', 26), ('Photography/RAW/Forest', 18),
        ('Photography/Exports/Spring', 11), ('Photography/Exports/Summer', 8),
        ('Photography/Catalogs', 5), ('Video/Edits', 22), ('Video/Audio', 7),
        ('Design/Source', 13), ('Design/Exports', 4), ('Documents/PDFs', 6),
        ('Archive/2025', 8), ('Archive/2024', 5),
    ):
        directory = scan_root / folder
        directory.mkdir(parents=True, exist_ok=True)
        with (directory / 'demo-data.bin').open('wb') as file:
            for _ in range(size):
                file.write(bytes(1024 * 1024))

app_bundle = app_bundle or REPO / 'build/AmberCommander.app'
app = app_bundle / 'Contents/app'
runtime = app_bundle / 'Contents/runtime/Contents/Home/bin'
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
output = capture_output or REPO / 'docs/assets/screenshots'
frames = session_root / 'frames'
animations = {
    'folder-tabs': [800, *([170] * 10), 1100],
    'filter-files': [650, *([195] * 6), 1450],
    'background-tasks': [1150, 680, 1150, *([450] * 7), 1400],
    'thumbnails-gallery': [850, 330, 650, 330, 650, 950],
    'quick-view': [1800, 1600, 1800, 1800],
    'folder-sizes': [1000, 850, 2300],
    'disk-usage-analyzer': [900, 2000, 850, 2000, 2800, 160, 2050, 900, 1900],
    'properties': [800, 900, 2600],
    'calculator': [850, 950, 2100],
    'syntax-colors': [850, 2300, 2500, 2700],
}
for view in animations:
    (frames / view).mkdir(parents=True)
output.mkdir(parents=True, exist_ok=True)
preferences = session_root/'preferences'
preferences.mkdir()
(preferences/'preferences.xml').write_text(
    '<prefs><theme><type>predefined</type><path>Amber Dark</path></theme>'
    '<check_for_updates_on_startup>false</check_for_updates_on_startup></prefs>')
args = [str(runtime/'java'), f'-javaagent:{agent}={output}',
        f'-Damber.showcase.root={root}',
        f'-Damber.showcase.frames={frames}',
        f'-Damber.showcase.quickViewOnly={str(options.only_quick_view).lower()}',
        f'-Damber.showcase.syntaxColorsOnly={str(options.only_syntax_colors).lower()}',
        f'-Damber.showcase.diskUsageOnly={str(options.only_disk_usage).lower()}']
for line in (app/'AmberCommander.cfg').read_text().splitlines():
    if line.startswith('java-options='):
        args.append(line.split('=',1)[1].replace('$APPDIR', str(app)))
args += ['-m', 'org.mucommander/com.mucommander.main.muCommander',
         '--preferences', str(session_root/'preferences')]
def write_animation(frames, output, delays):
    """Combine the true-color capture frames into a single, looping APNG."""
    def chunks(frame):
        png = frame.read_bytes()
        offset = 8
        while offset < len(png):
            length, kind = struct.unpack_from('>I4s', png, offset)
            yield kind, png[offset + 8:offset + 8 + length]
            offset += length + 12

    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))

    frame_files = sorted(frames.glob('*.png'))
    if len(frame_files) != len(delays):
        raise ValueError(f'{output.name}: expected {len(delays)} frames, got {len(frame_files)}')
    header = next(chunks(frame_files[0]))[1]
    width, height = struct.unpack_from('>II', header)
    sequence = 0
    with output.open('wb') as file:
        file.write(b'\x89PNG\r\n\x1a\n')
        file.write(chunk(b'IHDR', header))
        file.write(chunk(b'acTL', struct.pack('>II', len(frame_files), 0)))
        for index, (frame, milliseconds) in enumerate(zip(frame_files, delays)):
            frame_chunks = chunks(frame)
            if next(frame_chunks)[1] != header:
                raise ValueError(f'Frame format changed at {frame}')
            controls = struct.pack('>IIIIIHHBB', sequence, width, height, 0, 0, milliseconds, 1000, 0, 0)
            file.write(chunk(b'fcTL', controls))
            sequence += 1
            for kind, data in frame_chunks:
                if kind != b'IDAT':
                    continue
                if index == 0:
                    file.write(chunk(b'IDAT', data))
                else:
                    file.write(chunk(b'fdAT', struct.pack('>I', sequence) + data))
                    sequence += 1
        file.write(chunk(b'IEND', b''))


try:
    subprocess.run(args, check=True, timeout=90)
    if not options.only_quick_view:
        selected = animations
        if options.only_syntax_colors:
            selected = ['syntax-colors']
        elif options.only_disk_usage:
            selected = ['disk-usage-analyzer']
        for view in selected:
            delays = animations[view]
            write_animation(frames / view, output / f'{view}-motion.png', delays)
finally:
    session.cleanup()
print(f'Captured {"Quick View" if options.only_quick_view else "the gallery"} in {output}')
