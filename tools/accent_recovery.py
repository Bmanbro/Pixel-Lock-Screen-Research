#!/usr/bin/env python3
"""Export Prism's pending accent backup or restore it independently over USB."""
import argparse
import json
from pathlib import Path
import shlex
import subprocess
import xml.etree.ElementTree as ET

KEY = 'theme_customization_overlay_packages'


def export_record(xml, current, build):
    root = ET.fromstring(xml)
    values = {node.get('name'): node.text for node in root.findall('string')}
    pending = any(node.get('name') == 'pending' and node.get('value') == 'true'
                  for node in root.findall('boolean'))
    if not pending or values.get('applied') != current:
        raise RuntimeError('No owned Prism accent change to export')
    return {'key': KEY, 'original': values.get('original'), 'applied': current, 'build': build}


def restore_value(record, current, build):
    if record.get('key') != KEY or record.get('build') != build:
        raise RuntimeError('Recovery file does not match this build and setting')
    original = record['original']
    if current not in (original, record['applied']):
        raise RuntimeError('Theme changed independently; refusing to overwrite it')
    return original


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('action', choices=['export', 'restore'])
    p.add_argument('--serial', required=True)
    p.add_argument('--adb', default='adb')
    p.add_argument('--file', type=Path, required=True)
    args = p.parse_args()
    if args.file.resolve().is_relative_to(Path(__file__).resolve().parents[1]):
        p.error('Keep recovery data outside Git')

    def shell(*parts):
        result = subprocess.run([args.adb, '-s', args.serial, 'shell', shlex.join(parts)],
                                text=True, capture_output=True, timeout=20)
        if result.returncode:
            raise RuntimeError('ADB operation failed; no recovery confirmed')
        return result.stdout.rstrip('\n')

    raw = shell('settings', '--user', '0', 'get', 'secure', KEY)
    current = None if raw == 'null' else raw
    build = shell('getprop', 'ro.build.fingerprint')
    if args.action == 'export':
        xml = shell('run-as', 'dev.prism.lockstudio', 'cat', 'shared_prefs/native_accent_recovery.xml')
        record = export_record(xml, current, build)
        with args.file.open('x', encoding='utf-8') as f:
            args.file.chmod(0o600)
            json.dump(record, f, indent=2)
        print('Private accent recovery exported. Keep it outside Git.')
    else:
        original = restore_value(json.loads(args.file.read_text()), current, build)
        if current != original:
            if original is None:
                shell('settings', '--user', '0', 'delete', 'secure', KEY)
            else:
                shell('settings', '--user', '0', 'put', 'secure', KEY, original)
        verified = shell('settings', '--user', '0', 'get', 'secure', KEY)
        if verified != ('null' if original is None else original):
            raise RuntimeError('Accent restoration verification failed')
        print('Original system accent verified. Tap Restore system accent to clear app recovery state.')


if __name__ == '__main__':
    main()
