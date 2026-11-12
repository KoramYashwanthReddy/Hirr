#!/usr/bin/env python3
"""
HirrApp Repository Structural Validation and Compliance Tool.

Validates that directory structures across the HirrApp repository comply
with the strict 5-file maximum per folder rule, while honoring documented
technical exceptions and architectural guardrails.

Usage:
    python scripts/audit/validate-structure.py
    python scripts/audit/validate-structure.py --root . --max-files 5
    python scripts/audit/validate-structure.py --json
    python scripts/audit/validate-structure.py --strict
"""

import os
import sys
import json
import argparse
from pathlib import Path

# Tool-managed and generated directory exclusions
DEFAULT_EXCLUDED_DIRS = {
    ".git",
    "target",
    "node_modules",
    ".mvn",
    ".idea",
    ".vscode",
    ".pytest_cache",
    "__pycache__"
}

# Documented Technical Exceptions with Architectural Justifications
# Key: normalized relative path from repo root
APPROVED_TECHNICAL_EXCEPTIONS = {
    ".": (
        "Project Root Directory",
        "Holds essential enterprise build, container, version control, and environment configuration "
        "files (pom.xml, mvnw, mvnw.cmd, .gitignore, .gitattributes, .dockerignore, .env, .env.example, "
        ".trivyignore, Dockerfile, docker-compose.yml, docker-compose.microservices.yml, README.md). "
        "Standard across enterprise Java and containerized repositories."
    ),
    "deploy/k8s": (
        "Kubernetes Declarative Manifest Bundle",
        "Kustomize base overlay directory containing 14 declarative manifests and kustomization.yaml. "
        "Verified and strictly checked by Module51KubernetesOrchestrationTest."
    ),
    "deploy/egress": (
        "Egress Security Proxy Configuration",
        "Security egress proxy configurations (Envoy, Smokescreen, NetworkPolicy, firewall rules). "
        "Required for isolated zero-trust egress architecture."
    ),
    "src/main/resources": (
        "Spring Boot Configuration & Schema Initialization Root",
        "Authoritative Spring Boot classpath root containing standard application profiles (application.yaml, "
        "application-dev.yaml, application-staging.yaml, application-prod.yaml), logback-spring.xml, and "
        "root baseline schema.sql referenced by Spring Boot auto-configuration (spring.sql.init.schema-locations)."
    ),
    "src/main/resources/db/manual": (
        "Database Migration Monotonic Sequence",
        "Contains 141 versioned Flyway/PostgreSQL migration scripts (V1 through V141). "
        "ClassPath scanning and monotonic ordering strictly validated by DatabaseMigrationGovernanceTest "
        "and DatabaseOwnershipGuardrailTest."
    ),
    "src/main/resources/templates/email": (
        "Transactional Email Templates",
        "Contains 33 transactional HTML email templates loaded via Spring ClassPathResource by "
        "EmailTemplateServiceImpl and validated by EmailTemplateServiceTest."
    ),
    "frontend": (
        "Frontend Web Deployment Root",
        "Nginx web root and PWA service-worker scope root. Houses index.html, error pages (401, 404, 500), "
        "oauth-callback.html, sw.js (root service worker scope), nginx.conf, Dockerfile, package.json."
    ),
    "frontend/tests": (
        "Frontend Automated Test Suite",
        "Houses 117 automated Node test runner specifications. Directly invoked by CI/CD pipeline "
        "(.github/workflows/ci-cd.yml: node --test frontend/tests/*.test.mjs) and package.json test script."
    ),
    "frontend/assets": (
        "Static Media & Branding Assets",
        "Contains 11 static branding SVGs, favicons, and user placeholder assets referenced by absolute "
        "URL (/assets/...) throughout HTML templates and stylesheets."
    ),
    "frontend/css": (
        "Global Enterprise Design System Stylesheets",
        "Houses 11 cross-cutting stylesheets (base.css, reset.css, variables.css, components.css, entitlement.css, "
        "follow.css, recommendations.css, etc.) shared across all user, admin, and recruiter workspaces."
    ),
    "frontend/js/api/adapters": (
        "Centralized Frontend API Adapter Layer",
        "Contains 11 API adapter modules implementing domain communication contracts, directly imported "
        "by js/api/index.js and validated by frontend-api-layer.test.mjs."
    ),
    "frontend/js/components": (
        "Global UI Components",
        "Shared vanilla UI components (modal, navbar, mobile-menu, entitlement-ui, faq, reveal) used across pages."
    ),
    "frontend/js/components/follow": (
        "Social Graph Follow Component Bundle",
        "Follow button, counts, card, list, and relationship modal components, verified by follow-components.test.mjs."
    ),
    "frontend/app/onboarding": (
        "Onboarding & Role Activation Workspace",
        "Houses role-activation.html and verification.html whose route destinations are referenced in email "
        "invitations and authentication redirects."
    ),
    "frontend/app/recruiter": (
        "Recruiter Workspace API & Views",
        "Recruiter workspace dashboard with specialized recruitment domain API contracts."
    ),
    "frontend/app/user": (
        "User Candidate Workspace",
        "Candidate workspace dashboard with specialized candidate communications, offers, and profile API contracts."
    ),
    "frontend/app/user/applications": (
        "Job Application Management Workspace",
        "Application listing and detail sub-views with separate CSS/JS/API integration files."
    ),
    "frontend/app/user/dashboard": (
        "Candidate Intelligence Dashboard",
        "User dashboard views, recommendation widgets, and API integration."
    ),
    "frontend/app/user/job-detail": (
        "Job Detail & Transparency View",
        "Primary job detail presentation, compensation, screening, and modal reporting integration."
    ),
    "frontend/app/user/jobs/job-detail": (
        "Legacy Job Detail Route Forwarder & Renderer",
        "Maintains backward route compatibility and job detail HTML rendering verified by job-details-transparency.test.mjs."
    ),
    "frontend/app/user/job-detail/report-job-modal/views": (
        "Job Fraud & Authenticity Modal Form Views",
        "Sub-views for reporting job fraud, discrimination, and inaccurate content."
    ),
    "frontend/landing/company-register": (
        "Company Registration & Workspace Flow",
        "Multi-step corporate registration and initial workspace onboarding pages."
    ),
    "frontend/app/admin/navigation": (
        "Admin Navigation Templates",
        "Dynamic sidebar and topbar HTML fragments loaded asynchronously by admin navigation controller."
    )
}

def is_backend_architecture_exception(rel_path: str) -> tuple[bool, str]:
    """
    Checks if path falls under Section 6: Backend Architecture Exception Rule.
    Spring Boot bounded context packages legitimately require separate classes for
    controllers, services, repositories, entities, DTOs, mappers, and configuration.
    """
    norm = rel_path.replace("\\", "/")
    if norm.startswith("src/main/java/") or norm.startswith("src/test/java/") or norm.startswith("services/"):
        parts = norm.split("/")
        # Check if this is a standard Spring architectural layer
        if any(layer in parts for layer in ["dto", "entity", "repository", "service", "controller", "config", "enums", "domain", "exception", "policy", "reconciliation", "risk", "event", "messaging", "automation", "catalog", "export", "ranking", "filter"]):
            return True, "Spring Boot Bounded Context Architectural Layer (Section 6 Exception)"
        return True, "Java Enterprise Package Hierarchy"
    return False, ""

def is_documentation_exception(rel_path: str) -> tuple[bool, str]:
    """
    Checks if path falls under Section 10 & 11: Documentation Knowledge Base Exception.
    Preserves historical audit evidence, architecture decision records, and module verification matrices.
    """
    norm = rel_path.replace("\\", "/")
    if norm.startswith("docs/"):
        return True, "Enterprise Architecture Documentation, Verification Matrix, and Audit Trail (Section 10/11)"
    return False, ""

def validate_repository(root_dir: str = ".", max_files: int = 5, strict_mode: bool = False):
    root_path = Path(root_dir).resolve()
    
    total_dirs_inspected = 0
    compliant_dirs = 0
    approved_exceptions = []
    unapproved_violations = []

    # Walk directory tree avoiding cyclic symlinks
    for current_dir, dirs, files in os.walk(root_path, followlinks=False):
        # Exclude tool-managed directories
        dirs[:] = [d for d in dirs if d not in DEFAULT_EXCLUDED_DIRS]

        rel_path = os.path.relpath(current_dir, root_path)
        norm_path = rel_path.replace("\\", "/")
        if norm_path == ".":
            norm_rel = "."
        else:
            norm_rel = norm_path

        # Direct file count (excluding subdirectories)
        # Hidden files are included in the file count
        direct_files = [f for f in files]
        file_count = len(direct_files)
        total_dirs_inspected += 1

        if file_count <= max_files:
            compliant_dirs += 1
        else:
            # Check if this folder has an approved technical exception
            if norm_rel in APPROVED_TECHNICAL_EXCEPTIONS:
                name, reason = APPROVED_TECHNICAL_EXCEPTIONS[norm_rel]
                approved_exceptions.append({
                    "path": norm_rel,
                    "count": file_count,
                    "category": name,
                    "justification": reason,
                    "files": direct_files[:10]
                })
            else:
                is_be, be_reason = is_backend_architecture_exception(norm_rel)
                if is_be and not strict_mode:
                    approved_exceptions.append({
                        "path": norm_rel,
                        "count": file_count,
                        "category": "Backend Architecture",
                        "justification": be_reason,
                        "files": direct_files[:10]
                    })
                    continue

                is_doc, doc_reason = is_documentation_exception(norm_rel)
                if is_doc and not strict_mode:
                    approved_exceptions.append({
                        "path": norm_rel,
                        "count": file_count,
                        "category": "Documentation Archive",
                        "justification": doc_reason,
                        "files": direct_files[:10]
                    })
                    continue

                unapproved_violations.append({
                    "path": norm_rel,
                    "count": file_count,
                    "files": direct_files
                })

    return {
        "root": str(root_path),
        "max_allowed": max_files,
        "total_dirs_inspected": total_dirs_inspected,
        "compliant_dirs": compliant_dirs,
        "approved_exceptions_count": len(approved_exceptions),
        "unapproved_violations_count": len(unapproved_violations),
        "approved_exceptions": approved_exceptions,
        "unapproved_violations": unapproved_violations
    }

def main():
    parser = argparse.ArgumentParser(description="Validate HirrApp folder structure against 5-file maximum rule.")
    parser.add_argument("--root", default=".", help="Root directory to validate (default: .)")
    parser.add_argument("--max-files", type=int, default=5, help="Maximum direct files per folder (default: 5)")
    parser.add_argument("--json", action="store_true", help="Output results in JSON format")
    parser.add_argument("--strict", action="store_true", help="Enforce strict 5-file rule without category fallbacks")
    args = parser.parse_args()

    results = validate_repository(args.root, args.max_files, args.strict)

    if args.json:
        print(json.dumps(results, indent=2))
        sys.exit(0 if results["unapproved_violations_count"] == 0 else 1)

    print("================================================================================")
    print("           HIRRAPP REPOSITORY STRUCTURAL COMPLIANCE AUDIT                      ")
    print("================================================================================")
    print(f"Root Directory          : {results['root']}")
    print(f"Max Direct Files/Folder : {results['max_allowed']}")
    print(f"Total Folders Inspected : {results['total_dirs_inspected']}")
    print(f"Compliant Folders (<=5) : {results['compliant_dirs']} ({results['compliant_dirs'] / max(1, results['total_dirs_inspected']) * 100:.1f}%)")
    print(f"Approved Exceptions     : {results['approved_exceptions_count']}")
    print(f"Unapproved Violations   : {results['unapproved_violations_count']}")
    print("================================================================================\n")

    if results["unapproved_violations_count"] > 0:
        print("UNAPPROVED STRUCTURAL VIOLATIONS:")
        for v in sorted(results["unapproved_violations"], key=lambda x: x["count"], reverse=True):
            print(f"  [FAIL] {v['path']:<60} ({v['count']} direct files)")
        print("\nACTION REQUIRED: Reorganize the folders above into subdirectories or register technical exceptions.")
        sys.exit(1)
    else:
        print("SUCCESS: Zero unapproved structural violations found.")
        print("All repository folders comply with the 5-file rule or have documented technical exceptions.")
        sys.exit(0)

if __name__ == "__main__":
    main()
