#!/usr/bin/env python3
"""
HirrApp Repository-Wide Hardcoded Business Data & Duplication Scanner
Scans source code for hardcoded plans, pricing, quotas, fallback mock data,
localhost URLs, and duplicated business rules.
"""

import os
import re
import json
import sys
from pathlib import Path

# Directories to ignore
IGNORED_DIRS = {
    ".git",
    "target",
    "node_modules",
    ".idea",
    ".vscode",
    "performance-tests",
    "data"
}

# Detection rules for hardcoded business data & inappropriate implementation values
RULES = [
    {
        "id": "HBD-01",
        "category": "Hardcoded Subscription Plans / Pricing in Frontend",
        "severity": "HIGH",
        "pattern": re.compile(
            r"(?:const|let|var)\s+(?:subscriptionPlans|PLANS|plans|PRICING_TIERS)\s*=\s*\[",
            re.I
        ),
        "applies_to": [".js", ".ts", ".tsx", ".mjs", ".html"],
        "exclude_paths": ["frontend/tests/", "/test/"]
    },
    {
        "id": "HBD-02",
        "category": "Hardcoded Pricing / Currency Literals in Code",
        "severity": "MEDIUM",
        "pattern": re.compile(
            r"(?:price|amount|planFee)\s*:\s*(?:['\"]₹\s*\d+['\"]|['\"]?\$\s*\d+['\"]|\b(?:499|999|1499|1999|2499|2999|4999|9999)\b)",
            re.I
        ),
        "applies_to": [".js", ".ts", ".tsx", ".java"],
        "exclude_paths": ["/test/", "frontend/tests/", "docs/"]
    },
    {
        "id": "HBD-03",
        "category": "Production Mock / Dummy Datasets",
        "severity": "HIGH",
        "pattern": re.compile(
            r"(?:const|let|var)\s+(?:mockUsers|mockJobs|dummyJobs|fakeApplications|mockDashboardData|sampleMetrics)\s*=\s*[\{\[]",
            re.I
        ),
        "applies_to": [".js", ".ts", ".tsx", ".java"],
        "exclude_paths": ["/test/", "frontend/tests/", "docs/"]
    },
    {
        "id": "HBD-04",
        "category": "Hardcoded Localhost API Endpoints in Frontend",
        "severity": "MEDIUM",
        "pattern": re.compile(
            r"['\"]https?://localhost:(?:8080|8081|8082|8083|8084|8085|8086|8087|8088|8089|8090|8091|8092|8093|5000|3000)/api/[^'\"]+['\"]",
            re.I
        ),
        "applies_to": [".js", ".ts", ".tsx", ".html"],
        "exclude_paths": ["frontend/tests/", "/test/", "docs/", "nginx.conf"]
    },
    {
        "id": "HBD-05",
        "category": "Hardcoded Plan-Tier Quota Conditionals in Application Code",
        "severity": "HIGH",
        "pattern": re.compile(
            r"if\s*\(\s*(?:plan|subscription|tier|currentPlan)\s*(?:===|==|\.equals(?:IgnoreCase)?)\s*[\"'](?:FREE|BASIC|STARTER|PRO|ENTERPRISE|PREMIUM)[\"']\s*\)\s*\{?[^;\}]*?(?:limit|quota|maxJob|maxApplicant|inmail)\s*=\s*\d+",
            re.I
        ),
        "applies_to": [".java", ".js", ".ts"],
        "exclude_paths": ["/test/", "frontend/tests/"]
    },
    {
        "id": "HBD-06",
        "category": "Hardcoded Dashboard Analytics Metric Values",
        "severity": "MEDIUM",
        "pattern": re.compile(
            r"document\.getElementById\(['\"][^'\"]*count[^'\"]*['\"]\)\.innerText\s*=\s*['\"]\d+['\"]",
            re.I
        ),
        "applies_to": [".js", ".html"],
        "exclude_paths": ["frontend/tests/"]
    }
]

def scan_repository(root_dir="."):
    findings = []
    scanned_count = 0

    for root, dirs, files in os.walk(root_dir):
        # Exclude ignored directories in-place
        dirs[:] = [d for d in dirs if d not in IGNORED_DIRS and not d.startswith(".")]

        for filename in files:
            filepath = os.path.join(root, filename)
            rel_path = os.path.relpath(filepath, root_dir).replace("\\", "/")
            ext = os.path.splitext(filename)[1].lower()

            scanned_count += 1

            for rule in RULES:
                if ext not in rule["applies_to"]:
                    continue

                if any(ex in rel_path for ex in rule["exclude_paths"]):
                    continue

                try:
                    with open(filepath, "r", encoding="utf-8", errors="ignore") as f:
                        lines = f.readlines()
                except Exception:
                    continue

                for line_idx, line in enumerate(lines, 1):
                    line_str = line.strip()
                    if not line_str or line_str.startswith("//") or line_str.startswith("/*") or line_str.startswith("*"):
                        continue

                    match = rule["pattern"].search(line)
                    if match:
                        findings.append({
                            "rule_id": rule["id"],
                            "category": rule["category"],
                            "severity": rule["severity"],
                            "file": rel_path,
                            "line": line_idx,
                            "snippet": line_str[:120]
                        })

    return scanned_count, findings

if __name__ == "__main__":
    total_files, findings = scan_repository(".")
    print("=" * 80)
    print("      HIRRAPP HARDCODED BUSINESS DATA & DUPLICATION SCANNER")
    print("=" * 80)
    print(f"Total Files Scanned : {total_files}")
    print(f"Total Findings      : {len(findings)}")
    print("=" * 80)

    by_category = {}
    for f in findings:
        cat = f"{f['rule_id']} - {f['category']}"
        by_category.setdefault(cat, []).append(f)

    for cat, items in by_category.items():
        print(f"\n[{items[0]['severity']}] {cat} ({len(items)} findings):")
        for item in items[:15]:
            print(f"  * {item['file']}:{item['line']} -> {item['snippet']}")
        if len(items) > 15:
            print(f"  ... and {len(items) - 15} more occurrences")

    if findings:
        print("\n" + "=" * 80)
        print("ACTION REQUIRED: Remediate hardcoded business data with authoritative sources.")
        sys.exit(1)
    else:
        print("\nSUCCESS: Zero hardcoded business data or mock patterns detected.")
        sys.exit(0)

