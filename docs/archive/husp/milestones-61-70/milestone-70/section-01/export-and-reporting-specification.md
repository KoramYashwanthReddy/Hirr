# HUSP Module 70 — Export and Reporting Specification

## 1. Overview and RFC-4180 Compliance

Section 13 of the Module 70 specification provides for structured comparison reports in CSV format.

The export capability is implemented in `DefaultCandidateComparisonService.exportComparisonCsv(...)` and exposed via `POST /api/v1/search/comparison/export`.

### Guarantees:
- **RFC-4180 Adherence**: All fields containing commas, line breaks, or quotation marks are properly escaped using double quotation marks (`""`).
- **UTF-8 Encoding**: Multi-byte international names and technical characters are preserved without corruption.
- **Tenant Isolation**: Only candidates and jobs accessible to the calling principal's tenant can be exported.
- **Audit Disclaimer**: Appends mandatory non-automated hiring disclaimer to the report output.

---

## 2. Report Structure

The generated CSV consists of five distinct structural sections:

### Section 1: Report Metadata
```csv
"HirrApp HUSP — Candidate Comparison & Evaluation Report"
"Comparison Name:","Executive Candidate Shortlist"
"Job Title:","Senior Backend Engineer"
"Job ID:","101"
"Company:","Acme Corp"
"Evaluated At:","2026-11-02T20:30:00"
"Scoring Config Version:","v1.0.0"
"Candidate Count:","3"
```

### Section 2: Candidate Column Headers
```csv
"Evaluation Dimension","Criterion / Requirement","Benchmark","Alice Developer","Bob Architect","Charlie Coder"
"Profile Details","Headline","-","Senior Java Engineer","Cloud Specialist","Junior Backend Dev"
"Profile Details","Current Company","-","TechCorp","CloudSol","StartupCo"
```

### Section 3: Evaluation Matrix Rows
```csv
"Evidence-Based Match Score","Overall Match Score","100.0 Maximum Score","88.5 / 100","82.0 / 100","45.0 / 100"
"Eligibility & Compliance","Eligibility Decision","Mandatory Requirements Satisfied","ELIGIBLE","ELIGIBLE","INSUFFICIENT_INFORMATION"
"Required Skills","Required Skills Coverage","100% Target","75% (3/4)","50% (2/4)","25% (1/4)"
"Required Skills","Skill: Java","Required","Satisfied (Java)","Satisfied (Java)","Satisfied (Java)"
"Required Skills","Skill: Spring Boot","Required","Satisfied (Spring Boot)","Satisfied (Spring Boot)","Missing"
"Required Skills","Skill: PostgreSQL","Required","Satisfied (PostgreSQL)","Missing","Missing"
"Required Skills","Skill: Docker","Required","Missing","Missing","Missing"
"Preferred Skills","Preferred Skills Coverage","Preferred","50% (1/2)","100% (2/2)","0% (0/2)"
"Total Experience","Total Experience","Recorded Years","6.0 Years","8.0 Years","2.0 Years"
"Relevant Experience","Relevant Experience Match","Requisition Benchmark","6.0 Yrs (MET)","8.0 Yrs (EXCEEDS)","2.0 Yrs (BELOW)"
"Educational Qualifications","Educational Qualification","Degree Requirement","B.Tech CS (QUALIFICATION_MET)","M.S. SE (QUALIFICATION_MET)","Not Provided"
"Certifications","Verified Certifications","Required/Preferred Certs","1 Verified","1 Verified","None Recorded"
"Competency Coverage","Competency: Core Software Programming","Technical Competency","Covered (Java)","Covered (Java)","Covered (Java)"
"Competency Coverage","Competency: Backend System Engineering","Engineering Competency","Covered (Spring Boot)","Covered (Spring Boot)","Missing"
```

### Section 4: Comparative Insights
```csv
"Comparative Insights & Observations"
"Insight Type","Dimension","Title","Evidence","Description"
"Shared Strength","Required Skills","Shared Core Skill: Java","100% cohort overlap on canonical skill: Java","All 3 candidates in the comparison cohort satisfy the requirement for 'Java'."
"Unique Differentiator","Required Skills","Unique Skill Differentiator: PostgreSQL","Exclusive skill coverage in cohort","Alice Developer is the only candidate in the cohort possessing recorded experience with 'PostgreSQL'."
"Common Requirement Gap","Required Skills","Common Requirement Gap: Docker","0/3 candidates satisfy required skill","No candidate in the cohort has recorded evidence for required skill 'Docker'."
"Experience Leader","Relevant Experience","Experience Leader: Bob Architect","8.0 years vs cohort average","Bob Architect has the highest recorded relevant experience (8.0 years)."
"Missing or Insufficient Data","Educational Qualifications","Unrecorded Profile Data: Charlie Coder","Status: QUALIFICATION_NOT_PROVIDED","Charlie Coder has missing or unverified qualification data in their public profile record."
"Eligibility Assessment","Eligibility & Compliance","Cohort Eligibility Assessment","2/3 Eligible","2 of 3 candidates meet all mandatory eligibility criteria for 'Senior Backend Engineer'."
```

### Section 5: Mandatory Legal Disclaimer
```csv
"Disclaimer:","This factual comparison report was generated deterministically by HirrApp HUSP without AI, probabilistic scoring, or automated hiring decisions. Final recruitment decisions are exclusively reserved for authorized human personnel."
```

