#!/usr/bin/env python3
"""Reversible, explicitly targeted keyguard-layer and metadata experiment."""
import argparse
import json
from pathlib import Path
import shlex
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'dev.prism.skinprobe'
SERVICE = PACKAGE + '/' + PACKAGE + '.LayerProbe'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--adb', default='adb')
    parser.add_argument('--evidence-dir', type=Path, required=True)
    parser.add_argument('--install-and-test', action='store_true')
    args = parser.parse_args()
    out = args.evidence_dir.resolve()
    if out.is_relative_to(ROOT):
        parser.error('Use private evidence storage outside the repository.')
    apk = ROOT / 'probes/skinprobe/build/outputs/apk/debug/skinprobe-debug.apk'
    if not args.install_and_test:
        print('Dry run: install isolated probe; save accessibility settings; enable visual layer; '
              'record control metadata; restore exact settings; uninstall probe. No clock setting changes.')
        return
    out.mkdir(parents=True, exist_ok=True, mode=0o700)
    base = [args.adb, '-s', args.serial]

    def run(*parts, check=True):
        result = subprocess.run(base + list(parts), capture_output=True, timeout=60)
        if check and result.returncode:
            raise RuntimeError('Device operation failed; no command arguments or device identifiers logged.')
        return result

    def shell(*parts):
        return run('shell', shlex.join(parts)).stdout.decode().strip()

    if not apk.is_file():
        raise RuntimeError('Build :skinprobe:assembleDebug first.')
    if run('get-state').stdout.strip() != b'device':
        raise RuntimeError('Authorize the selected device first.')
    if run('shell', 'pm', 'path', PACKAGE, check=False).stdout.strip():
        raise RuntimeError('Probe already installed; refusing to overwrite it.')
    if shell('getprop', 'ro.product.model') != 'Pixel 7 Pro' or shell('getprop', 'ro.build.id') != 'CP3A.261005.002.A1':
        raise RuntimeError('This experiment is scoped to the tested Pixel build.')
    keys = ['enabled_accessibility_services', 'accessibility_enabled']
    original = {key: shell('settings', '--user', '0', 'get', 'secure', key) for key in keys}
    recovery = out / 'accessibility-backup.json'
    if recovery.exists():
        raise RuntimeError('Use a new evidence directory to preserve previous recovery data.')
    recovery.write_text(json.dumps(original, indent=2))
    recovery.chmod(0o600)
    installed = False
    try:
        run('install', str(apk))
        installed = True
        time.sleep(3)
        shell('am', 'start', '-n', PACKAGE + '/.ProbeStart')
        time.sleep(2)
        previous = '' if original[keys[0]] == 'null' else original[keys[0]]
        shell('settings', '--user', '0', 'put', 'secure', keys[0], ':'.join(filter(None, [previous, SERVICE])))
        shell('settings', '--user', '0', 'put', 'secure', keys[1], '1')
        time.sleep(3)
        if SERVICE not in shell('settings', '--user', '0', 'get', 'secure', keys[0]):
            raise RuntimeError('Android did not retain probe registration.')
        shell('input', 'keyevent', 'KEYCODE_SLEEP')
        time.sleep(1)
        shell('input', 'keyevent', 'KEYCODE_WAKEUP')
        time.sleep(2)
        data = shell('run-as', PACKAGE, 'cat', 'files/bounds.json')
        json.loads(data)
        (out / 'locked-control-metadata.json').write_text(data)
        print('Captured metadata only. Inspect actual visibility separately; registration is not rendering proof.')
    finally:
        failures = []
        for key, value in original.items():
            try:
                shell('settings', '--user', '0', 'delete' if value == 'null' else 'put', 'secure', key,
                      *(() if value == 'null' else (value,)))
                if shell('settings', '--user', '0', 'get', 'secure', key) != value:
                    raise RuntimeError('Setting readback differs')
            except (RuntimeError, subprocess.TimeoutExpired):
                failures.append(key)
        if installed:
            try:
                run('uninstall', PACKAGE)
            except (RuntimeError, subprocess.TimeoutExpired):
                failures.append('probe package')
        if failures:
            raise RuntimeError('Cleanup needs retry: ' + ', '.join(failures) + '. Keep the private recovery file.')
        print('Exact accessibility settings restored; isolated probe removed.')


if __name__ == '__main__':
    main()
