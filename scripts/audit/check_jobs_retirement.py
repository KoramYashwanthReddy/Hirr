"""Reject exact Java references to the twelve retired monolith Jobs tables/types."""
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
TABLES = """
job_form_versions job_forms job_screening_criterion_items job_screening_criteria
job_syndication_publications job_risk_assessments requisition_approval_stages
company_requisition_workflow_templates job_requisition_audits job_alert_deliveries
bulk_job_row_results bulk_job_batches
""".split()
ENTITIES = """
JobFormVersion JobForm ScreeningCriterionItem ScreeningCriteria
JobScreeningCriterionItem JobScreeningCriteria JobSyndicationPublication
JobRiskAssessment RequisitionApprovalStage CompanyRequisitionWorkflowTemplate
JobRequisitionAudit JobAlertDelivery BulkJobRowResult BulkJobBatch
""".split()
NAMES = TABLES + ENTITIES + [name + "Repository" for name in ENTITIES]
TOKEN = re.compile(r"\b(?:" + "|".join(map(re.escape, NAMES)) + r")\b")


def main():
    matches = []
    file_count = 0
    for directory in ("src/main/java", "src/test/java"):
        for path in (ROOT / directory).rglob("*.java"):
            file_count += 1
            for line, source in enumerate(path.read_text(encoding="utf-8-sig").splitlines(), 1):
                tokens = TOKEN.findall(source)
                if tokens:
                    matches.append({"path": path.relative_to(ROOT).as_posix(), "line": line, "tokens": tokens})
    print(json.dumps({
        "scope": ["src/main/java", "src/test/java"],
        "scannedJavaFiles": file_count,
        "retiredTableNames": TABLES,
        "retiredClassNames": NAMES[len(TABLES):],
        "matchCount": len(matches),
        "matches": matches,
    }, indent=2))
    return 1 if matches else 0


if __name__ == "__main__":
    raise SystemExit(main())
