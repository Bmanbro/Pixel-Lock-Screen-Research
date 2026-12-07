#!/usr/bin/env python3
"""Explicit-target permission probes. Installs only the two dedicated probe APKs.

Keeps raw evidence outside Git and uninstalls both packages in finally.
Does not modify clock settings, wallpaper, authentication, or boot configuration.
"""
import argparse
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1]
PACKAGES = {
    'clockprobe': 'dev.prism.clockprobe',
    'overlayprobe': 'dev.prism.overlayprobe',
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', default='adb')
    parser.add_argument('--serial', required=True)
    parser.add_argument('--evidence-dir', required=True, type=Path)
    parser.add_argument('--install-and-test', action='store_true', required=True)
    args = parser.parse_args()
    evidence = args.evidence_dir.resolve()
    if evidence.is_relative_to(ROOT):
        parser.error('Keep raw device evidence outside the repository')
    evidence.mkdir(parents=True, exist_ok=True)
    records = []

    def run(*command, required=False):
        p = subprocess.run([args.adb, '-s', args.serial, *command],
                           capture_output=True, text=True, timeout=60)
        record = {'command': list(command), 'exit': p.returncode,
                  'stdout': p.stdout.replace(args.serial, '[DEVICE]'),
                  'stderr': p.stderr.replace(args.serial, '[DEVICE]')}
        records.append(record)
        (evidence / 'package-probes.json').write_text(json.dumps(records, indent=2))
        if required and p.returncode:
            raise RuntimeError(f'Command failed: {command[0]} (see private evidence)')
        return p

    if run('get-state', required=True).stdout.strip() != 'device':
        raise RuntimeError('The selected device is not ready')
    for module, package in PACKAGES.items():
        if 'package:' in run('shell', 'pm', 'path', package).stdout:
            raise RuntimeError(f'Refusing to overwrite an existing {package}')
        apk = ROOT / 'probes' / module / 'build/outputs/apk/debug' / f'{module}-debug.apk'
        if not apk.is_file():
            raise RuntimeError(f'Build {module} first')
    installed = []
    try:
        run('shell', 'pidof', 'com.android.systemui', required=True)
        for module, package in PACKAGES.items():
            apk = ROOT / 'probes' / module / 'build/outputs/apk/debug' / f'{module}-debug.apk'
            # Add before install so a timeout after a successful installation still triggers cleanup.
            installed.append(package)
            run('install', str(apk))  # Installation rejection is an expected probe outcome.
        run('shell', 'cmd', 'package', 'query-services', '--brief',
            '-a', 'com.android.systemui.action.PLUGIN_CLOCK_PROVIDER')
        run('shell', 'pm', 'grant', 'dev.prism.clockprobe', 'com.android.systemui.permission.PLUGIN')
        if 'package:' in run('shell', 'pm', 'path', 'dev.prism.overlayprobe').stdout:
            run('shell', 'cmd', 'overlay', 'enable', '--user', '0', 'dev.prism.overlayprobe')
            run('shell', 'cmd', 'overlay', 'dump', 'dev.prism.overlayprobe')
        run('shell', 'cmd', 'overlay', 'lookup', 'com.android.systemui',
            'com.android.systemui:dimen/large_clock_text_size')
        run('shell', 'dumpsys', 'activity', 'service',
            'com.android.systemui/.SystemUIService', 'KeyguardClockLog')
    finally:
        cleanup_failed = []
        for package in reversed(installed):
            if 'package:' not in run('shell', 'pm', 'path', package).stdout:
                continue
            if run('uninstall', package).returncode:
                cleanup_failed.append(package)
        run('shell', 'pidof', 'com.android.systemui')
        run('shell', 'cmd', 'overlay', 'lookup', 'com.android.systemui',
            'com.android.systemui:dimen/large_clock_text_size')
        for package in PACKAGES.values():
            if 'package:' in run('shell', 'pm', 'path', package).stdout:
                cleanup_failed.append(package)
        if cleanup_failed:
            raise RuntimeError(f'Probe cleanup needs attention: {cleanup_failed}')
    print(f'Probe commands completed; evaluate expected denials in {evidence / "package-probes.json"}')
    print('Both probe packages removed.')


if __name__ == '__main__':
    main()
