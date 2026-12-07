#!/usr/bin/env python3
"""Back up or restore the one secure setting used by Prism. No root required."""
import argparse
import json
from pathlib import Path
import shlex
import subprocess

KEY = 'lock_screen_custom_clock_face'


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('action', choices=['backup', 'restore'])
    p.add_argument('--serial', required=True)
    p.add_argument('--adb', default='adb')
    p.add_argument('--file', type=Path, required=True, help='Private JSON path outside this repository')
    args = p.parse_args()
    root = Path(__file__).resolve().parents[1]
    if args.file.resolve().is_relative_to(root):
        p.error('Keep device recovery data outside Git')

    def shell(*parts):
        result = subprocess.run([args.adb, '-s', args.serial, 'shell', shlex.join(parts)],
                                text=True, capture_output=True, timeout=20)
        if result.returncode:
            raise RuntimeError('ADB command failed; device settings were not confirmed')
        return result.stdout.rstrip('\n')

    current = shell('settings', '--user', '0', 'get', 'secure', KEY)
    build = shell('getprop', 'ro.build.fingerprint')
    if args.action == 'backup':
        # Refuse a snapshot of an already hidden clock: it cannot serve as recovery.
        if current != 'null' and json.loads(current).get('seedColor') == 0:
            raise RuntimeError('Clock is already transparent; restore in Prism before backing up')
        with args.file.open('x', encoding='utf-8') as f:
            json.dump({'key': KEY, 'original': current, 'build': build}, f, indent=2)
        args.file.chmod(0o600)
        print('Saved original clock configuration. Keep this private file until after uninstalling Prism.')
        return
    saved = json.loads(args.file.read_text())
    if saved['key'] != KEY or saved['build'] != build:
        raise RuntimeError('Recovery file does not match this Android build and setting')
    original = saved['original']
    if current != original:
        expected = json.loads(original) if original != 'null' else {'clockId': 'DEFAULT'}
        expected['seedColor'] = 0
        if current == 'null' or json.loads(current) != expected:
            raise RuntimeError('Clock changed independently; refusing to overwrite the newer choice')
        if original == 'null':
            shell('settings', '--user', '0', 'delete', 'secure', KEY)
        else:
            shell('settings', '--user', '0', 'put', 'secure', KEY, original)
    if shell('settings', '--user', '0', 'get', 'secure', KEY) != original:
        raise RuntimeError('Restore verification failed')
    print('Original clock setting verified. Reopen Prism to clear its pending recovery state.')


if __name__ == '__main__':
    main()
