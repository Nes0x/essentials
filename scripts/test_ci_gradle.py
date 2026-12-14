"""Test the CI retry classifier without running Gradle or accessing the network."""
import tempfile
import time
import unittest
from pathlib import Path
from ci_gradle import CENTRAL, MIRROR, attempt_environment, retry_reason


class RetryTests(unittest.TestCase):
    def test_rate_limit(self):
        self.assertEqual(retry_reason("https://repo.maven.apache.org/maven2/a.jar: 429", time.time()), "Maven Central rate limit")

    def test_alternate_endpoint(self):
        base = {"JAVA_TOOL_OPTIONS": f"-Drobolectric.dependency.repo.url={CENTRAL} -Dkeep=true", "OTHER": "unchanged"}
        env = attempt_environment(base, True)
        self.assertEqual(env["CI_MAVEN_MIRROR"], "1")
        self.assertIn(MIRROR, env["JAVA_TOOL_OPTIONS"])
        self.assertIn("-Dkeep=true", env["JAVA_TOOL_OPTIONS"])
        self.assertEqual(env["OTHER"], "unchanged")
        self.assertIn(CENTRAL, base["JAVA_TOOL_OPTIONS"])
        self.assertEqual(attempt_environment(env, False)["JAVA_TOOL_OPTIONS"], base["JAVA_TOOL_OPTIONS"])
        self.assertEqual(retry_reason(f"{MIRROR}/a.jar: 429", time.time()), "Maven Central rate limit")

    def test_plugin_resolution(self):
        self.assertEqual(retry_reason("could not resolve plugin artifact 'a:b:1'", time.time()), "Gradle plugin resolution failure")

    def test_compile_error(self):
        self.assertIsNone(retry_reason("Compilation error; BUILD FAILED", time.time()))

    def test_robolectric_only(self):
        with tempfile.TemporaryDirectory() as tmp:
            reports = Path(tmp)
            started = time.time() - 1
            (reports / "a.xml").write_text('<testsuite><testcase><failure message="Failed to fetch maven artifact org.robolectric:android-all"/></testcase></testsuite>')
            output = ":app:testDebugUnitTest FAILED"
            self.assertEqual(retry_reason(output, started, reports), "Robolectric runtime download failure")
            self.assertIsNone(retry_reason(output, time.time() + 1, reports))
            (reports / "b.xml").write_text('<testsuite><testcase><failure message="assertion failed"/></testcase></testsuite>')
            self.assertIsNone(retry_reason(output, started, reports))


if __name__ == "__main__":
    unittest.main()
