# Security and Confidentiality Report — Module 53

## 1. Zero Recruiter Leakage Principle
A cornerstone requirement for HirrApp Candidate Analytics is **complete isolation** between candidate transparency and internal employer recruitment deliberations:

| Information Asset | Candidate Visibility | Enforcement Mechanism |
| :--- | :--- | :--- |
| Application Status | **Visible** | Standard public status: `APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN` |
| Application Timestamps | **Visible** | Canonical `created_at` and `updated_at` |
| Scheduled Interview Rounds | **Visible** | Round name (`TECHNICAL`, `VIDEO`, etc.) and date/time |
| Recruiter Private Notes | **STRICTLY HIDDEN** | Excluded from JPA entity projections and analytics DTOs |
| Interviewer Scorecards | **STRICTLY HIDDEN** | No scorecard queries or ratings surfaced |
| Internal Rubrics & Criteria | **STRICTLY HIDDEN** | Private rubric evaluation models remain isolated in company tenant schemas |
| Confidential Deliberations | **STRICTLY HIDDEN** | Recruiter comments and feedback notes omitted |

---

## 2. Cross-Candidate Tenant Isolation
Every query executed in `CandidateCareerAnalyticsServiceImpl` verifies that the `userId` in the session matches the authenticated Spring Security `UserPrincipal`. No candidate can inspect another user's metrics, drill-down records, or CSV exports.
Attempts to query or modify non-owned accounts produce immediate `ResourceNotFoundException` or `AccessDeniedException`.

---

## 3. CSV Formula Injection Defense (CWE-1236)
When exporting data to CSV, spreadsheet software (such as Microsoft Excel, LibreOffice Calc, or Google Sheets) treats cells starting with specific characters as executable formulas or external commands (DDE).

HirrApp enforces strict RFC 4180 sanitization:
```java
private String escapeCsv(String input) {
    if (input == null) return "\"\"";
    String val = input;
    if (!val.isEmpty()) {
        char first = val.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            val = "'" + val; // Prepend apostrophe to neutralize execution
        }
    }
    val = val.replace("\"", "\"\"");
    return "\"" + val + "\"";
}
```
Verified via test suite `CandidateCareerAnalyticsTest.testExportCsv_FormulaInjectionSanitization`:
- Input: `=cmd|' /C calc'!A0` -> Output: `"'=cmd|' /C calc'!A0"`
- Input: `+2+5` -> Output: `"'+2+5"`
- Input: `-TestLocation` -> Output: `"'-TestLocation"`
- Input: `@SUM(1+1)` -> Output: `"'@SUM(1+1)"`
- Input: `\tTabbedTitle` -> Output: `"'\tTabbedTitle"`

