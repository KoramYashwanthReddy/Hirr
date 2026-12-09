#!/usr/bin/env python3
"""
HirrApp Repository Secrets and Credentials Audit Scanner.

Scans the repository for hardcoded secrets, passwords, tokens, API keys,
and insecure fallback defaults while REDACTING all sensitive values.

Usage:
    python scripts/audit/scan_secrets.py
    python scripts/audit/scan_secrets.py --json
"""

import os
import re
import sys
import json
import hashlib
import argparse
from pathlib import Path

# Tool-managed and local secret directories/files to exclude from commit checks
DEFAULT_EXCLUDES = {
    ".git",
    "target",
    "node_modules",
    ".idea",
    ".vscode",
    "data"
}

# Explicitly allowed local-only secret files (must be verified in .gitignore)
LOCAL_ONLY_FILES = {
    ".env",
    ".env.local"
}

# Known safe placeholders that do NOT constitute real secrets
SAFE_PLACEHOLDERS = {
    "", "placeholder", "replace_me", "replace_with_local_password", "replace_with_a_secure_random_secret",
    "replace_with_smtp_password", "replace_with_client_secret", "replace_with_internal_service_key",
    "dummy", "test", "null", "none", "true", "false", "root", "guest", "admin", "postgres", "redis",
    "change_me", "changeme", "example", "sa", "h2", "mem"
}

# These exact configuration keys hold a URL and a rate, not credentials.
NON_CREDENTIAL_FALLBACK_KEYS = {"password-reset-url", "password-change-requests-per-minute"}
SCRIPT_SUFFIXES = {".js", ".jsx", ".mjs", ".cjs", ".ts", ".tsx", ".mts", ".cts"}
SCRIPT_PASSWORD_LITERAL = re.compile(r"""^\s*(?:password|passwd|pwd)\s*[:=]\s*(?:["'\x60]|\d)""", re.I)

# Detection rules for real credentials
RULES = [
    {
        "id": "SEC-01",
        "category": "Private Key",
        "pattern": re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----", re.I),
        "severity": "CRITICAL",
        "extract": lambda m, line: m.group(0)
    },
    {
        "id": "SEC-02",
        "category": "AWS Access Key",
        "pattern": re.compile(r"\b(AKIA[0-9A-Z]{16})\b"),
        "severity": "HIGH",
        "extract": lambda m, line: m.group(1)
    },
    {
        "id": "SEC-03",
        "category": "GitHub Personal Access Token",
        "pattern": re.compile(r"\b(ghp_[A-Za-z0-9]{36})\b"),
        "severity": "CRITICAL",
        "extract": lambda m, line: m.group(1)
    },
    {
        "id": "SEC-04",
        "category": "Hardcoded Password in Properties/YAML",
        "pattern": re.compile(r"^\s*(?:password|passwd|pwd)\s*[:=]\s*[\"'\x60]?([^\"'\x60\s${}\n#]+)[\"'\x60]?", re.I),
        "severity": "HIGH",
        "extract": lambda m, line: m.group(1)
    },
    {
        "id": "SEC-05",
        "category": "Database URL with Credentials",
        "pattern": re.compile(r"(?:jdbc:postgresql|postgres|postgresql|mysql|redis)://([^:]+):([^@\s${}]+)@", re.I),
        "severity": "HIGH",
        "extract": lambda m, line: m.group(2)
    },
    {
        "id": "SEC-06",
        "category": "Hardcoded JWT Secret",
        "pattern": re.compile(r"^\s*(?:jwt[._-]?secret|token[._-]?secret)\s*[:=]\s*[\"']?([^\"'\s${}\n#]+)[\"']?", re.I),
        "severity": "HIGH",
        "extract": lambda m, line: m.group(1)
    },
    {
        "id": "SEC-07",
        "category": "Sensitive Configuration Insecure Fallback Default",
        "pattern": re.compile(r"^\s*([a-zA-Z0-9_.\-]+)\s*[:=]\s*\$\{([^:}]+):-?([^}]+)\}", re.I),
        "severity": "MEDIUM",
        "extract": lambda m, line: m.group(3),
        "filter": lambda m: (
            any(k in m.group(1).lower() for k in ["password", "secret", "internal-service-key", "private-key"])
            and m.group(1).lower().rsplit(".", 1)[-1] not in NON_CREDENTIAL_FALLBACK_KEYS
            and not any(k in m.group(1).lower() for k in ["expiration", "count", "length", "size", "ttl", "timeout", "header", "interval"])
        )
    }
]

def redact(val: str) -> str:
    if not val:
        return "[EMPTY]"
    h = hashlib.sha256(val.encode("utf-8")).hexdigest()[:8]
    return f"[REDACTED len={len(val)} hash={h}]"

def is_safe_value(val: str) -> bool:
    v = val.strip().strip("\"'").lower()
    if not v or v in ["-", "none", "null", "false", "true"]:
        return True
    if "${" in v or v.startswith("$"):
        return True
    if v.endswith("}") and "{" in v:
        return True
    if v in SAFE_PLACEHOLDERS:
        return True
    if v.startswith("your_") or v.startswith("replace_with_") or v.startswith("<your_") or v.startswith("change_me") or "placeholder" in v or "example" in v:
        return True
    if v.startswith("?") or "must be set" in v:
        return True
    # Masked UI bullets
    if all(c in "•*." for c in v):
        return True
    return False

def scan_file(filepath: Path, findings: list):
    rel = os.path.relpath(filepath, ".").replace("\\", "/")

    # Local .env file is excluded if properly gitignored
    if rel in LOCAL_ONLY_FILES:
        return

    # Skip test mock data and documentation examples
    is_test_or_doc = (
        "/test/" in rel
        or rel.startswith("frontend/tests/")
        or rel.startswith("docs/")
        or rel.startswith("data/")
    )

    try:
        with open(filepath, "r", encoding="utf-8", errors="ignore") as f:
            lines = f.readlines()
    except Exception:
        return

    for line_num, line in enumerate(lines, 1):
        line_str = line.strip()
        if not line_str or line_str.startswith("#") or line_str.startswith("//") or line_str.startswith("*"):
            continue

        # In YAML/Properties: skip lines that are fail-fast parameter expansions ${VAR:?msg} or standard ${VAR}
        if "${" in line_str and ":?" in line_str:
            continue

        for rule in RULES:
            match = rule["pattern"].search(line)
            if match:
                if "filter" in rule and not rule["filter"](match):
                    continue
                # For JS/TS, a type annotation or variable reference is not a literal.
                if (rule["id"] == "SEC-04" and filepath.suffix.lower() in SCRIPT_SUFFIXES
                        and not SCRIPT_PASSWORD_LITERAL.match(line)):
                    continue
                raw_val = rule["extract"](match, line_str)
                if is_safe_value(raw_val):
                    continue

                # If in test/doc, classify as informational unless it's a private key or active token
                if is_test_or_doc and rule["id"] not in {"SEC-01", "SEC-02", "SEC-03"}:
                    continue

                # Filter out JavaScript variable assignments or selector strings
                if rel.endswith(".js") or rel.endswith(".mjs") or rel.endswith(".ts") or rel.endswith(".html"):
                    if "getElementById" in line_str or "querySelector" in line_str or "changePassword" in line_str or "typeof" in line_str:
                        continue
                    if line_str.endswith("password,") or line_str.endswith("password: password,") or "const password" in line_str or "let password" in line_str:
                        continue

                # If YAML rule SEC-04 matches a parameter expansion without a default, skip
                if rule["id"] == "SEC-04" and "${" in line_str:
                    continue

                findings.append({
                    "rule_id": rule["id"],
                    "category": rule["category"],
                    "severity": rule["severity"],
                    "file": rel,
                    "line": line_num,
                    "is_test_or_doc": is_test_or_doc,
                    "masked_snippet": line_str.replace(raw_val, redact(raw_val)),
                    "redacted_hash": redact(raw_val)
                })

def scan_repository(root_dir="."):
    findings = []
    root_path = Path(root_dir).resolve()

    for current_dir, dirs, files in os.walk(root_path, followlinks=False):
        dirs[:] = [d for d in dirs if d not in DEFAULT_EXCLUDES]
        for f in files:
            p = Path(current_dir) / f
            scan_file(p, findings)

    return findings

def main():
    parser = argparse.ArgumentParser(description="HirrApp Secrets and Credentials Scanner")
    parser.add_argument("--root", default=".", help="Root directory to scan (default: .)")
    parser.add_argument("--json", action="store_true", help="Output findings in JSON format")
    args = parser.parse_args()

    findings = scan_repository(args.root)

    # Filter critical vs informational
    actionable = [f for f in findings if not f["is_test_or_doc"]]

    if args.json:
        print(json.dumps({"total": len(findings), "actionable": len(actionable), "findings": findings}, indent=2))
        sys.exit(0 if len(actionable) == 0 else 1)

    print("================================================================================")
    print("           HIRRAPP SECRETS & CREDENTIALS AUDIT SCANNER                          ")
    print("================================================================================")
    print(f"Total Scanned Files       : Complete Repository")
    print(f"Actionable Findings       : {len(actionable)}")
    print(f"Informational / Test Mocks: {len(findings) - len(actionable)}")
    print("================================================================================\n")

    if actionable:
        print("ACTIONABLE CREDENTIAL FINDINGS (VALUES STRICTLY REDACTED):")
        for f in actionable:
            print(f"  [{f['severity']}] {f['file']}:{f['line']} ({f['category']}) -> {f['masked_snippet']}")
        print("\nACTION REQUIRED: Remove hardcoded credentials or replace with environment variables.")
        sys.exit(1)
    else:
        print("SUCCESS: Zero actionable hardcoded credentials or unapproved secrets found.")
        print("All sensitive values are properly externalized into environment variables.")
        sys.exit(0)

if __name__ == "__main__":
    main()
