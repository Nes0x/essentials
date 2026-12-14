import unittest
from visual_frame_report import parse_report


class VisualFrameReportTest(unittest.TestCase):
    def test_summary(self):
        data = parse_report("Total frames rendered: 100\nJanky frames: 10 (10.00%)\n95th percentile: 19ms\n")
        self.assertEqual(data, {"total": 100, "janky": 10, "p95_ms": 19.0, "jank_pct": 10.0})

    def test_missing_and_duplicate_metrics_are_not_guessed(self):
        self.assertEqual(parse_report("no data"), {})
        self.assertNotIn("jank_pct", parse_report("Total frames rendered: 0\nJanky frames: 0 (0%)"))
        self.assertNotIn("total", parse_report("Total frames rendered: 100\nTotal frames rendered: 200"))
