import tempfile
import unittest
from pathlib import Path

from scan_secrets import scan_file


class ScannerRegressionTest(unittest.TestCase):
    def scan(self, name, content):
        with tempfile.TemporaryDirectory(dir=Path.cwd()) as directory:
            file = Path(directory) / name
            file.write_text(content, encoding="utf-8")
            findings = []
            scan_file(file, findings)
            return findings

    def test_script_types_and_references_are_not_password_literals(self):
        for suffix in (".ts", ".tsx", ".js"):
            with self.subTest(suffix=suffix):
                source = "password: string;\npassword: password.trim(),\n"
                self.assertEqual([], self.scan("auth" + suffix, source))

    def test_quoted_script_passwords_still_fail(self):
        fake = "synthetic" + "-credential-123"
        for quote in ("'", '"', chr(96)):
            with self.subTest(quote=quote):
                results = self.scan("auth.tsx", "password: " + quote + fake + quote + ",\n")
                self.assertEqual(["SEC-04"], [item["rule_id"] for item in results])
                self.assertNotIn(fake, results[0]["masked_snippet"])

    def test_only_exact_noncredential_fallbacks_are_excluded(self):
        prefix = "$" + "{"
        content = (
            "password-change-requests-per-minute: " + prefix + "RATE_LIMIT:5}\n"
            "password-reset-url: " + prefix + "URL:http://localhost:8080/reset}\n"
            "internal-service-key: " + prefix + "INTERNAL_KEY:synthetic-credential-123}\n"
        )
        self.assertEqual([("SEC-07", 3)], [(r["rule_id"], r["line"]) for r in self.scan("config.yaml", content)])

    def test_unquoted_config_password_still_fails(self):
        results = self.scan("config.yaml", "password: " + "synthetic-credential-123\n")
        self.assertEqual(["SEC-04"], [item["rule_id"] for item in results])


if __name__ == "__main__":
    unittest.main()
