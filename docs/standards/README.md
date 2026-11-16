# Documentation evidence standards

- Source code, build manifests, configuration, migrations and executable test results are evidence; old documentation is not.
- A file or class proves existence only. Do not infer successful workflow behavior from a name.
- Use statuses: `IMPLEMENTED_VERIFIED`, `IMPLEMENTED_UNVERIFIED`, `PARTIALLY_IMPLEMENTED`, `PLANNED`, `MISSING`, `BLOCKED`, `NOT_APPLICABLE`.
- Use severities: `P0_CRITICAL`, `P1_HIGH`, `P2_MEDIUM`, `P3_LOW`, `INFO`.
- Every finding should include path/class/method or command evidence, impact, recommendation and verification method.
- Mark unavailable evidence `UNVERIFIED`, `UNKNOWN`, or `NOT_RUN` explicitly.
- In this documentation tree, use Markdown with Mermaid and editable `.puml` only. No exported diagram assets.
- Limit every subfolder to five direct files. Role workflow directories, if created, contain exactly five prescribed files.
- Update inventories from code and test results; never promote a proposed improvement to current behavior.
