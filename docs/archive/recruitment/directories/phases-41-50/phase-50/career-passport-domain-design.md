# Career Passport Domain Architecture & Completeness Engine

## 1. Domain Concept
The **Career Passport** is the candidate-controlled nexus in HirrApp. Rather than treating candidate information merely as an attachment to job applications, the Career Passport elevates the candidate's professional identity into an autonomous, portable entity.

```mermaid
classDiagram
    class CareerPassportSummaryDto {
        +Long userId
        +Long candidateId
        +CandidateProfileDto profile
        +ProfileCompletionResponse completeness
        +List~CandidateResumeDto~ resumes
        +List~CandidateCoverLetterDto~ coverLetters
        +List~CandidateReusableAnswerDto~ reusableAnswers
        +int totalResumes
        +int totalCoverLetters
        +int totalReusableAnswers
        +boolean hasDefaultResume
        +boolean hasDefaultCoverLetter
        +String visibility
        +LocalDateTime lastUpdated
    }
    class CandidateCoverLetter {
        +Long id
        +Long userId
        +String title
        +String content
        +boolean isDefault
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
    }
    class CandidateReusableAnswer {
        +Long id
        +Long userId
        +String questionKey
        +String questionLabel
        +String answerText
        +String category
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
    }
    CareerPassportSummaryDto "1" *-- "many" CandidateCoverLetter
    CareerPassportSummaryDto "1" *-- "many" CandidateReusableAnswer
```

---

## 2. Completeness Scoring Engine
Profile completeness calculation operates deterministically without subjective scoring or AI:
- **Baseline Foundation (100% breakdown)**:
  - Professional Summary / Headline: 20%
  - Verified Employment History (at least 1 record): 25%
  - Education History (at least 1 degree/program): 15%
  - Competency Skills (at least 3 tagged skills): 20%
  - Primary Active Resume Uploaded: 20%
- **Actionable Guidance**:
  - The completeness payload lists incomplete sections and provides explicit, non-judgmental prompts (e.g. "Upload an active resume to unlock 1-click application prefill").

---

## 3. Candidate Sovereignty Invariants
1. **Ownership**: All records in `candidate_cover_letters` and `candidate_reusable_answers` belong strictly to `user_id`.
2. **Zero Involuntary Exposure**: Career Passport data is never discoverable by recruiters unless the candidate explicitly applies to a job or toggles their profile visibility to `PUBLIC` or `AUTHENTICATED`.
3. **Decoupled Lifecycle**: A candidate may edit, archive, or completely erase items in their Career Passport without corrupting or modifying past job applications.

