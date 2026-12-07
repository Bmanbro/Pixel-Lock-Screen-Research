import contextlib
import io
import json
from pathlib import Path
import shlex
import tempfile
import types
import unittest
from unittest.mock import patch
import clock_recovery


class RecoveryTest(unittest.TestCase):
    def invoke(self, action, path, state):
        def fake_run(command, **kwargs):
            args = shlex.split(command[-1])
            if args[0] == 'getprop':
                output = state.get('build', 'test-build')
            elif args[3] == 'get':
                output = state['value']
            else:
                state['value'] = 'null' if args[3] == 'delete' else args[6]
                output = ''
            return types.SimpleNamespace(returncode=0, stdout=output + '\n')
        argv = ['clock_recovery.py', action, '--serial', 'TEST', '--file', str(path)]
        with patch('sys.argv', argv), patch('subprocess.run', fake_run), contextlib.redirect_stdout(io.StringIO()):
            clock_recovery.main()

    def test_exact_round_trip_and_no_backup_overwrite(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'backup.json'
            original = '{ "clockId": "DEFAULT", "seedColor": -123 }'
            state = {'value': original}
            self.invoke('backup', path, state)
            with self.assertRaises(FileExistsError): self.invoke('backup', path, state)
            state['value'] = '{"clockId":"DEFAULT","seedColor":0}'
            self.invoke('restore', path, state)
            self.assertEqual(original, state['value'])

    def test_missing_setting_restores_by_deletion(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'backup.json'; state = {'value': 'null'}
            self.invoke('backup', path, state)
            state['value'] = '{"clockId":"DEFAULT","seedColor":0}'
            self.invoke('restore', path, state)
            self.assertEqual('null', state['value'])

    def test_changed_clock_or_build_is_preserved(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'backup.json'; state = {'value': 'null'}
            self.invoke('backup', path, state)
            state['value'] = '{"clockId":"METRO"}'
            with self.assertRaises(RuntimeError): self.invoke('restore', path, state)
            self.assertEqual('{"clockId":"METRO"}', state['value'])
            state.update(value='null', build='different-build')
            with self.assertRaises(RuntimeError): self.invoke('restore', path, state)

    def test_transparent_clock_is_not_accepted_as_original(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'backup.json'
            with self.assertRaises(RuntimeError):
                self.invoke('backup', path, {'value': '{"clockId":"DEFAULT","seedColor":0}'})
            self.assertFalse(path.exists())
