# Module 28: Candidate, Recruiter & Interview Communication Management
## Template Management & Rendering

### 1. Template Engine Architecture
The `RecruitmentTemplateEngine` provides unified template rendering, versioning, variable validation, and XSS sanitization across the entire recruitment lifecycle.

```
                    ┌────────────────────────────┐
                    │ Raw Template String & Vars │
                    └─────────────┬──────────────┘
                                  │
                                  ▼
                    ┌────────────────────────────┐
                    │ HtmlUtils.htmlEscape(var)  │  <-- Escapes <, >, &, ', "
                    └─────────────┬──────────────┘
                                  │
                                  ▼
                    ┌────────────────────────────┐
                    │ Regex Token Matcher        │  <-- Matches {{variableName}}
                    │ Safe Replacement Engine    │  <-- Empty string fallback
                    └─────────────┬──────────────┘
                                  │
                                  ▼
                    ┌────────────────────────────┐
                    │ Rendered Sanitized Message │
                    └────────────────────────────┘
```

---

### 2. Standard System-Seeded Default Templates

The engine initializes 10 system default templates covering the complete recruitment lifecycle:

| Template Key | Category | Subject Template | Supported Variables |
|---|---|---|---|
| `APP_STATUS_UPDATE` | `APPLICATION_STATUS` | `Status Update: {{jobTitle}} at {{companyName}}` | `candidateName,jobTitle,companyName,status,notes` |
| `INTERVIEW_INVITATION` | `INTERVIEW_INVITATION` | `Interview Invitation: {{jobTitle}} at {{companyName}}` | `candidateName,jobTitle,companyName,interviewDate,interviewTime,meetingLink` |
| `INTERVIEW_SCHEDULE_CHANGE` | `INTERVIEW_SCHEDULE_CHANGE` | `Interview Rescheduled: {{jobTitle}} at {{companyName}}` | `candidateName,jobTitle,companyName,newDate,newTime,meetingLink` |
| `INTERVIEW_CANCELLATION` | `INTERVIEW_CANCELLATION` | `Interview Cancelled: {{jobTitle}} at {{companyName}}` | `candidateName,jobTitle,companyName,reason` |
| `INTERVIEW_REMINDER` | `INTERVIEW_REMINDER` | `Reminder: Upcoming Interview for {{jobTitle}}` | `candidateName,jobTitle,companyName,interviewDate,interviewTime,meetingLink` |
| `OFFER_NOTIFICATION` | `OFFER_NOTIFICATION` | `Congratulations! Job Offer: {{jobTitle}} at {{companyName}}` | `candidateName,jobTitle,companyName,salary,expiryDate` |
| `OFFER_REMINDER` | `OFFER_REMINDER` | `Reminder: Action Required on Job Offer for {{jobTitle}}` | `candidateName,jobTitle,companyName,expiryDate` |
| `PRE_HIRE_VERIFICATION` | `PRE_HIRE_VERIFICATION` | `Pre-Hire Onboarding Verification: {{companyName}}` | `candidateName,companyName,portalUrl` |
| `PRE_HIRE_ADDITIONAL_INFO` | `PRE_HIRE_ADDITIONAL_INFO` | `Action Required: Additional Information for Background Verification` | `candidateName,companyName,requirementName,notes` |
| `FINAL_HIRING_CONFIRMATION` | `FINAL_HIRING_CONFIRMATION` | `Welcome to {{companyName}}! Final Hiring Confirmed` | `candidateName,companyName` |

---

### 3. Template Resolution & Company Overrides
When resolving a template for a company:
1. The engine first searches for a company-specific active template matching `(companyId, templateKey)`:
   `templateRepository.findByTemplateKeyAndCompanyId(templateKey, companyId)`
2. If none exists, it falls back to the system default template:
   `templateRepository.findByTemplateKeyAndIsSystemDefaultTrue(templateKey)`
3. If neither exists, an informative `ResourceNotFoundException` is thrown.

---

### 4. Interactive Template Preview
Recruiters can preview templates in real time prior to sending via:
`POST /api/v1/recruitment/communications/templates/preview`

```json
{
  "templateKey": "INTERVIEW_INVITATION",
  "variables": {
    "candidateName": "Alice Smith",
    "jobTitle": "Lead Architect",
    "companyName": "Acme Corp",
    "interviewDate": "Nov 2, 2026",
    "interviewTime": "11:00 AM",
    "meetingLink": "https://meet.acme.com/lead-arch"
  }
}
```

Response:
```json
{
  "templateKey": "INTERVIEW_INVITATION",
  "templateName": "Interview Invitation",
  "subject": "Interview Invitation: Lead Architect at Acme Corp",
  "renderedBody": "Hello Alice Smith, you are invited for an interview on Nov 2, 2026 at 11:00 AM. Meeting link: https://meet.acme.com/lead-arch"
}
```
All variables are rendered with zero danger of script execution or markup tampering.

