import os
from pathlib import Path
import subprocess
import unittest


SCRIPT = Path(__file__).resolve().parent / "release-version.sh"


class ReleaseVersionTests(unittest.TestCase):
    def run_version(self, ref, ref_name, input_version=""):
        env = dict(os.environ, GITHUB_REF=ref, GITHUB_REF_NAME=ref_name, INPUT_VERSION=input_version)
        return subprocess.run(
            ["bash", str(SCRIPT)], env=env, text=True, capture_output=True, check=False
        )

    def test_tag_versions(self):
        for tag, expected in (
            ("0.1", "0.1.0"),
            ("1.2.3", "1.2.3"),
            ("v0.1", "0.1.0"),
            ("v1.2.3", "1.2.3"),
        ):
            with self.subTest(tag=tag):
                result = self.run_version(f"refs/tags/{tag}", tag)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(result.stdout.strip(), expected)

    def test_branch_versions(self):
        for version, expected in (("0.1", "0.1.0"), ("1.2.3", "1.2.3")):
            with self.subTest(version=version):
                result = self.run_version("refs/heads/main", "main", version)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(result.stdout.strip(), expected)

    def test_invalid_versions_are_rejected(self):
        for tag in ("0", "0.01", "v1.2.3-beta", "1.2.3.4", "feature/test"):
            with self.subTest(tag=tag):
                result = self.run_version(f"refs/tags/{tag}", tag)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("::error::", result.stderr)


if __name__ == "__main__":
    unittest.main()
