from pathlib import Path
import plistlib
import shutil
import subprocess
import sys
import tempfile
import time

fixtures = Path(__file__).resolve().parent
app = Path(sys.argv[1]).resolve() / 'Contents'
appdir = app / 'app'
mods = appdir / 'mods'
java_bin = app / 'runtime/Contents/Home/bin'
launcher = app / 'MacOS/AmberCommander'
plist = plistlib.loads((app / 'Info.plist').read_bytes())
assert plist['CFBundleShortVersionString'] == '0.1.0'
assert 'arm64' in subprocess.check_output(['file', str(launcher)], text=True)
with tempfile.TemporaryDirectory(prefix='amber-macos15-') as name:
    base = Path(name)
    input_folder = base / 'input'
    input_folder.mkdir()
    for fixture in ['normal.7z', 'bzip-source.txt']:
        shutil.copyfile(fixtures / fixture, input_folder / fixture)
    preferences = base / 'preferences'
    preferences.mkdir()
    log = base / 'startup.log'
    with log.open('wb') as stream:
        process = subprocess.Popen([str(launcher), '--preferences', str(preferences), str(input_folder)],
                                   stdout=stream, stderr=subprocess.STDOUT)
        try:
            for _ in range(120):
                output = log.read_text(errors='replace')
                if process.poll() is not None:
                    raise RuntimeError(f'Native launcher exited early: {process.returncode}')
                if 'core initialized' in output:
                    time.sleep(2)
                    assert process.poll() is None
                    print('PASS: native launcher started from the mounted DMG', flush=True)
                    break
                time.sleep(0.25)
            else:
                raise RuntimeError('Native launcher did not initialize')
        finally:
            print(log.read_text(errors='replace')[-10000:], flush=True)
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=8)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=5)
    opts = [line.split('=', 1)[1].replace('$APPDIR', str(appdir)) for line in
            (appdir / 'AmberCommander.cfg').read_text().splitlines() if line.startswith('java-options=')]
    opts[opts.index('-cp') + 1] += ':' + str(base)
    home = base / 'home'
    (home / 'Library/Preferences/AmberCommander').mkdir(parents=True)
    subprocess.run([str(java_bin/'javac'), '-cp', f'{mods}/*:{mods}/lib/*', '-d', str(base),
                    str(fixtures/'SevenZipAudit.java')], check=True, timeout=30)
    subprocess.run([str(java_bin/'java'), *opts, '--module-path', str(mods),
                    f'-Duser.home={home}', f'-Daudit.home={base}', 'SevenZipAudit'], check=True, timeout=60)
