"""Check Kotlin alarm-dump patterns with ICU, the regex engine Android uses.

Desktop Java accepts some invalid ICU patterns; ordinary JVM unit tests did
not catch the literal-brace crash. Use the system ICU when it is available.
"""

import ctypes
import ctypes.util
import re
import sys
import unittest
from pathlib import Path


class AlarmRegexIcuTest(unittest.TestCase):
    def test_alarm_patterns_compile_in_icu(self):
        library_name = ctypes.util.find_library("icui18n")
        if not library_name:
            self.skipTest("System ICU library unavailable")
        library = ctypes.CDLL(library_name)
        version = re.search(r"\.so\.(\d+)", library_name)
        suffixes = ["", "_" + version.group(1)] if version else [""]
        for suffix in suffixes:
            try:
                compile_regex = getattr(library, "uregex_open" + suffix)
                close_regex = getattr(library, "uregex_close" + suffix)
                break
            except AttributeError:
                continue
        else:
            self.skipTest("System ICU regex symbols unavailable")
        compile_regex.restype = ctypes.c_void_p
        compile_regex.argtypes = [
            ctypes.POINTER(ctypes.c_uint16), ctypes.c_int32, ctypes.c_uint32,
            ctypes.c_void_p, ctypes.POINTER(ctypes.c_int32),
        ]
        close_regex.argtypes = [ctypes.c_void_p]
        close_regex.restype = None

        path = (Path(__file__).resolve().parents[1] / "app/src/main/java/com/sameerasw/essentials"
                / "island/plugins/alarm/PendingClockAlarm.kt")
        patterns = re.findall(r'Regex\(\s*"""(.*?)"""', path.read_text(encoding="utf-8"), re.S)
        self.assertEqual(len(patterns), 4, "Check all four alarm parser patterns")
        encoding = "utf-16-le" if sys.byteorder == "little" else "utf-16-be"
        for pattern in patterns:
            with self.subTest(pattern=pattern):
                encoded = pattern.encode(encoding)
                units = (ctypes.c_uint16 * (len(encoded) // 2)).from_buffer_copy(encoded)
                status = ctypes.c_int32(0)
                handle = compile_regex(units, len(units), 0, None, ctypes.byref(status))
                try:
                    self.assertLessEqual(status.value, 0, "ICU rejected this regex")
                    self.assertTrue(handle)
                finally:
                    if handle:
                        close_regex(handle)


if __name__ == "__main__":
    unittest.main()
