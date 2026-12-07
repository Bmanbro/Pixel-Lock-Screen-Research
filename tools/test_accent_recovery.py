import unittest
from accent_recovery import export_record, restore_value, KEY


class AccentRecoveryTests(unittest.TestCase):
    def test_export_and_exact_restore(self):
        xml='<map><string name="original">{ "old": 42 }</string><string name="applied">{}</string><boolean name="pending" value="true"/></map>'
        record=export_record(xml,'{}','build')
        self.assertEqual(restore_value(record,'{}','build'),'{ "old": 42 }')
        self.assertEqual(restore_value(record,'{ "old": 42 }','build'),'{ "old": 42 }')

    def test_absent_original_and_new_theme_guard(self):
        record=export_record('<map><string name="applied">{}</string><boolean name="pending" value="true"/></map>','{}','build')
        self.assertIsNone(restore_value(record,'{}','build'))
        with self.assertRaises(RuntimeError):restore_value(record,'new theme','build')
        with self.assertRaises(RuntimeError):restore_value(record,'{}','new build')
        with self.assertRaises(RuntimeError):export_record('<map/>','{}','build')


if __name__=='__main__':unittest.main()
