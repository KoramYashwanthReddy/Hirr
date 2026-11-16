# Documentation acceptance criteria

| ID | Acceptance criterion | Verification |
|---|---|---|
| AC-DOC-01 | `docs/` is the only documentation root and uses Markdown or PlantUML only. | Enumerate all files recursively. |
| AC-DOC-02 | Every backend package and controller-backed capability is indexed. | Compare docs folder names with source package inventory. |
| AC-DOC-03 | Role workflow folders derive from literal controller role annotations and contain exactly five prescribed files. | Folder/file count check. |
| AC-DOC-04 | Claims distinguish source evidence from runtime verification. | Manual documentation review; statuses explicit. |
| AC-DOC-05 | Internal relative Markdown links resolve. | Scripted link-target check. |
| AC-DOC-06 | Every documentation subfolder has at most five direct files. | Recursive direct-file count. |
| AC-DOC-07 | Tests and diagram parsers are reported as run only when actually executed. | Command output recorded in verification report. |

## Application acceptance criteria needing product-owner definition

Workflow-specific business outcomes, SLOs, availability, accessibility conformance, data retention, tenant isolation, and role-specific acceptance criteria are UNKNOWN until requirements and runtime evidence are reviewed.
