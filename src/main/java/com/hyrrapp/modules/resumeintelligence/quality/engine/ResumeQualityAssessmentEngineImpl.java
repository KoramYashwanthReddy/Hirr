package com.hyrrapp.modules.resumeintelligence.quality.engine;

import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.*;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentCategory;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentSeverity;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentStatus;
import com.hyrrapp.modules.resumeintelligence.quality.enums.CategoryCompletenessStatus;
import com.hyrrapp.modules.resumeintelligence.quality.model.*;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Component
public class ResumeQualityAssessmentEngineImpl implements ResumeQualityAssessmentEngine {

    public static final String RULE_SET_VERSION = "v1.0";
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Override
    public ResumeQualityAssessmentProfile evaluateQuality(ResumeQualityAssessmentContext context) {
        long startTime = System.currentTimeMillis();

        List<CategoryAssessmentResult> categoryResults = new ArrayList<>();
        List<QualityIssue> allIssues = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        List<String> dataLimitations = new ArrayList<>();

        int passedRules = 0;
        int failedRules = 0;
        int skippedRules = 0;

        // 1. Evaluate Document Structure (15 pts)
        CategoryAssessmentResult docResult = evaluateDocumentStructure(context, allIssues, recommendations, dataLimitations);
        categoryResults.add(docResult);
        passedRules += docResult.getPassedRulesCount();
        failedRules += docResult.getFailedRulesCount();
        skippedRules += docResult.getSkippedRulesCount();

        // 2. Evaluate Contact Information (20 pts)
        CategoryAssessmentResult contactResult = evaluateContactInformation(context, allIssues, recommendations, dataLimitations);
        categoryResults.add(contactResult);
        passedRules += contactResult.getPassedRulesCount();
        failedRules += contactResult.getFailedRulesCount();
        skippedRules += contactResult.getSkippedRulesCount();

        // 3. Evaluate Professional Summary (0 base pts, bonus up to 2 pts)
        CategoryAssessmentResult summaryResult = evaluateProfessionalSummary(context, allIssues, recommendations);
        categoryResults.add(summaryResult);
        passedRules += summaryResult.getPassedRulesCount();
        failedRules += summaryResult.getFailedRulesCount();
        skippedRules += summaryResult.getSkippedRulesCount();

        // 4. Evaluate Employment History & Timeline (30 pts)
        CategoryAssessmentResult expResult = evaluateEmploymentHistory(context, allIssues, recommendations, dataLimitations);
        categoryResults.add(expResult);
        passedRules += expResult.getPassedRulesCount();
        failedRules += expResult.getFailedRulesCount();
        skippedRules += expResult.getSkippedRulesCount();

        // 5. Evaluate Skills (20 pts)
        CategoryAssessmentResult skillsResult = evaluateSkills(context, allIssues, recommendations, dataLimitations);
        categoryResults.add(skillsResult);
        passedRules += skillsResult.getPassedRulesCount();
        failedRules += skillsResult.getFailedRulesCount();
        skippedRules += skillsResult.getSkippedRulesCount();

        // 6. Evaluate Education (15 pts)
        CategoryAssessmentResult eduResult = evaluateEducation(context, allIssues, recommendations, dataLimitations);
        categoryResults.add(eduResult);
        passedRules += eduResult.getPassedRulesCount();
        failedRules += eduResult.getFailedRulesCount();
        skippedRules += eduResult.getSkippedRulesCount();

        // 7. Evaluate Certifications (0 base pts, bonus up to 2 pts)
        CategoryAssessmentResult certResult = evaluateCertifications(context, allIssues, recommendations);
        categoryResults.add(certResult);
        passedRules += certResult.getPassedRulesCount();
        failedRules += certResult.getFailedRulesCount();
        skippedRules += certResult.getSkippedRulesCount();

        // 8. Evaluate Projects (0 base pts, bonus up to 2 pts)
        CategoryAssessmentResult projResult = evaluateProjects(context, allIssues, recommendations);
        categoryResults.add(projResult);
        passedRules += projResult.getPassedRulesCount();
        failedRules += projResult.getFailedRulesCount();
        skippedRules += projResult.getSkippedRulesCount();

        // 9. Evaluate Languages (0 base pts, bonus up to 2 pts)
        CategoryAssessmentResult langResult = evaluateLanguages(context, allIssues, recommendations);
        categoryResults.add(langResult);
        passedRules += langResult.getPassedRulesCount();
        failedRules += langResult.getFailedRulesCount();
        skippedRules += langResult.getSkippedRulesCount();

        // Calculate overall score (capped at 100)
        int rawScore = docResult.getScore() + contactResult.getScore() + expResult.getScore()
                + skillsResult.getScore() + eduResult.getScore() + summaryResult.getScore()
                + certResult.getScore() + projResult.getScore() + langResult.getScore();
        int overallScore = Math.min(100, Math.max(0, rawScore));

        // Count severity levels
        int criticalCount = 0;
        int errorCount = 0;
        int warningCount = 0;
        int infoCount = 0;
        for (QualityIssue issue : allIssues) {
            switch (issue.getSeverity()) {
                case CRITICAL -> criticalCount++;
                case ERROR -> errorCount++;
                case WARNING -> warningCount++;
                case INFO -> infoCount++;
            }
        }

        // Deduplicate recommendations
        List<String> dedupRecommendations = new ArrayList<>(new LinkedHashSet<>(recommendations));

        AssessmentStatus status = AssessmentStatus.fromScore(overallScore);
        if (criticalCount > 0) {
            status = AssessmentStatus.INSUFFICIENT_DATA;
        }

        return ResumeQualityAssessmentProfile.builder()
                .resumeVersionId(context.getResumeVersionId())
                .documentId(context.getDocumentId())
                .candidateId(context.getCandidateId())
                .overallScore(overallScore)
                .status(status)
                .ruleSetVersion(RULE_SET_VERSION)
                .categoryResults(categoryResults)
                .issues(allIssues)
                .recommendations(dedupRecommendations)
                .passedRulesCount(passedRules)
                .failedRulesCount(failedRules)
                .skippedRulesCount(skippedRules)
                .totalIssuesCount(allIssues.size())
                .criticalIssuesCount(criticalCount)
                .errorIssuesCount(errorCount)
                .warningIssuesCount(warningCount)
                .infoIssuesCount(infoCount)
                .dataLimitations(dataLimitations)
                .calculatedAt(LocalDateTime.now())
                .durationMs(System.currentTimeMillis() - startTime)
                .build();
    }

    private CategoryAssessmentResult evaluateDocumentStructure(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs,
            List<String> dataLimitations) {

        String text = ctx.getNormalizedText();
        int length = text != null ? text.trim().length() : ctx.getTextLength();

        if (text == null && length == 0) {
            dataLimitations.add("Document text extraction was unavailable during assessment");
            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                    .categoryName(AssessmentCategory.DOCUMENT_STRUCTURE.getDisplayName())
                    .status(CategoryCompletenessStatus.UNAVAILABLE)
                    .score(0)
                    .maxScore(15)
                    .passedRulesCount(0)
                    .failedRulesCount(0)
                    .skippedRulesCount(3)
                    .issuesCount(0)
                    .issues(Collections.emptyList())
                    .summary("Document text extraction not yet performed for this version.")
                    .build();
        }

        List<QualityIssue> issues = new ArrayList<>();
        int score = 0;
        int passed = 0;
        int failed = 0;

        // Rule 1: Text presence & length (5 pts)
        if (length < 50) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("DOC_TEXT_EMPTY")
                    .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                    .severity(AssessmentSeverity.CRITICAL)
                    .title("Document text is empty or unextractable")
                    .message("The document contains less than 50 characters of extractable text.")
                    .recommendation("Re-upload a standard document with digital text or apply OCR if the document is scanned.")
                    .affectedSection("DOCUMENT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        } else if (length < 200) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("DOC_TEXT_TOO_SHORT")
                    .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                    .severity(AssessmentSeverity.WARNING)
                    .title("Document contains very little text")
                    .message("The document contains under 200 characters, which may indicate partial or incomplete resume content.")
                    .recommendation("Ensure the uploaded document contains the complete resume text.")
                    .affectedSection("DOCUMENT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            score += 2;
            failed++;
        } else {
            score += 5;
            passed++;
        }

        // Rule 2: Section structure recognized (5 pts)
        SectionRecognitionResultDto secDto = ctx.getSectionResult();
        int sectionCount = (secDto != null && secDto.getSections() != null) ? secDto.getSections().size() : 0;
        if (sectionCount == 0) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("DOC_NO_SECTIONS")
                    .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                    .severity(AssessmentSeverity.WARNING)
                    .title("No clear resume sections recognized")
                    .message("Standard headings (Experience, Education, Skills) could not be segmented.")
                    .recommendation("Format section headings clearly on dedicated lines (e.g., 'Work Experience', 'Education').")
                    .affectedSection("DOCUMENT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        } else if (sectionCount < 3) {
            score += 2;
            passed++;
        } else {
            score += 5;
            passed++;
        }

        // Rule 3: No unclassified / corrupted layout artifacts (5 pts)
        if (ctx.isRequiresOcr()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("DOC_OCR_REQUIRED")
                    .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                    .severity(AssessmentSeverity.CRITICAL)
                    .title("Rasterized or scanned PDF detected")
                    .message("The document contains rasterized imagery requiring optical character recognition.")
                    .recommendation("Upload an original text-based PDF or Word document for highest extraction fidelity.")
                    .affectedSection("DOCUMENT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        } else {
            score += 5;
            passed++;
        }

        CategoryCompletenessStatus status;
        if (score >= 12) status = CategoryCompletenessStatus.COMPLETE;
        else if (score >= 6) status = CategoryCompletenessStatus.PARTIALLY_COMPLETE;
        else status = CategoryCompletenessStatus.INCOMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.DOCUMENT_STRUCTURE)
                .categoryName(AssessmentCategory.DOCUMENT_STRUCTURE.getDisplayName())
                .status(status)
                .score(score)
                .maxScore(15)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary("Document contains " + length + " characters and " + sectionCount + " segmented sections.")
                .build();
    }

    private CategoryAssessmentResult evaluateContactInformation(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs,
            List<String> dataLimitations) {

        ExtractedContactProfileDto contact = ctx.getContactProfile();
        if (contact == null) {
            dataLimitations.add("Contact extraction was unavailable during assessment");
            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .categoryName(AssessmentCategory.CONTACT_INFORMATION.getDisplayName())
                    .status(CategoryCompletenessStatus.UNAVAILABLE)
                    .score(0)
                    .maxScore(20)
                    .passedRulesCount(0)
                    .failedRulesCount(0)
                    .skippedRulesCount(6)
                    .issuesCount(0)
                    .issues(Collections.emptyList())
                    .summary("Contact information extraction not yet performed for this version.")
                    .build();
        }

        List<QualityIssue> issues = new ArrayList<>();
        int score = 0;
        int passed = 0;
        int failed = 0;

        // Rule 1: Full Name (8 pts)
        if (contact.getFullName() != null && !contact.getFullName().isBlank()) {
            score += 8;
            passed++;
        } else {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("CONT_NAME_MISSING")
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .severity(AssessmentSeverity.CRITICAL)
                    .title("Candidate full name is missing")
                    .message("A clear candidate personal name could not be identified.")
                    .recommendation("Place candidate full name prominently at the top of the resume.")
                    .affectedSection("CONTACT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        }

        // Rule 2: Email presence & validity (8 pts)
        if (contact.getPrimaryEmail() != null && !contact.getPrimaryEmail().isBlank()) {
            if (EMAIL_PATTERN.matcher(contact.getPrimaryEmail().trim()).matches()) {
                score += 8;
                passed++;
            } else {
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("CONT_EMAIL_INVALID")
                        .category(AssessmentCategory.CONTACT_INFORMATION)
                        .severity(AssessmentSeverity.ERROR)
                        .title("Candidate email address appears malformed")
                        .message("The extracted email (" + contact.getPrimaryEmail() + ") does not follow standard email format.")
                        .recommendation("Verify the candidate email address format.")
                        .affectedSection("CONTACT")
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
                recs.add(issue.getRecommendation());
                failed++;
            }
        } else {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("CONT_EMAIL_MISSING")
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .severity(AssessmentSeverity.ERROR)
                    .title("Email address is missing")
                    .message("No contact email address was found in the resume header.")
                    .recommendation("Include a primary email address so hiring teams can contact the candidate.")
                    .affectedSection("CONTACT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        }

        // Rule 3: Phone presence (4 pts)
        if (contact.getPrimaryPhone() != null && !contact.getPrimaryPhone().isBlank()) {
            score += 4;
            passed++;
        } else {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("CONT_PHONE_MISSING")
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .severity(AssessmentSeverity.WARNING)
                    .title("Phone number is missing")
                    .message("No direct telephone contact number was extracted.")
                    .recommendation("Include a phone number with country/area code.")
                    .affectedSection("CONTACT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        }

        // Rule 4: Location (Informational)
        String locationStr = contact.getFormattedLocation() != null ? contact.getFormattedLocation()
                : (contact.getCity() != null ? contact.getCity() : contact.getCountry());
        if (locationStr == null || locationStr.isBlank()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("CONT_LOCATION_MISSING")
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .severity(AssessmentSeverity.INFO)
                    .title("Location / City is unstated")
                    .message("Geographic location (City, State, or Country) was not explicitly stated.")
                    .recommendation("Adding city and state or country assists recruiters with location-based matching.")
                    .affectedSection("CONTACT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
        }

        // Rule 5: Professional links (Informational)
        if ((contact.getLinkedinUrl() == null || contact.getLinkedinUrl().isBlank())
                && (contact.getGithubUrl() == null || contact.getGithubUrl().isBlank())
                && (contact.getPortfolioUrl() == null || contact.getPortfolioUrl().isBlank())) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("CONT_LINKS_MISSING")
                    .category(AssessmentCategory.CONTACT_INFORMATION)
                    .severity(AssessmentSeverity.INFO)
                    .title("Professional links not detected")
                    .message("No LinkedIn, GitHub, or portfolio website URLs were found.")
                    .recommendation("Consider including a LinkedIn or portfolio link to showcase work evidence.")
                    .affectedSection("CONTACT")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
        }

        CategoryCompletenessStatus status;
        if (score >= 18) status = CategoryCompletenessStatus.COMPLETE;
        else if (score >= 8) status = CategoryCompletenessStatus.PARTIALLY_COMPLETE;
        else status = CategoryCompletenessStatus.INCOMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.CONTACT_INFORMATION)
                .categoryName(AssessmentCategory.CONTACT_INFORMATION.getDisplayName())
                .status(status)
                .score(score)
                .maxScore(20)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary("Name: " + (contact.getFullName() != null ? contact.getFullName() : "Missing")
                        + ", Email: " + (contact.getPrimaryEmail() != null ? contact.getPrimaryEmail() : "Missing"))
                .build();
    }

    private CategoryAssessmentResult evaluateProfessionalSummary(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs) {

        List<QualityIssue> issues = new ArrayList<>();
        int bonusScore = 0;
        int passed = 0;
        int failed = 0;

        SectionRecognitionResultDto secDto = ctx.getSectionResult();
        RecognizedSectionDto summarySec = null;
        if (secDto != null && secDto.getSections() != null) {
            for (RecognizedSectionDto s : secDto.getSections()) {
                if ("SUMMARY".equalsIgnoreCase(String.valueOf(s.getSectionType()))
                        || "OBJECTIVE".equalsIgnoreCase(String.valueOf(s.getSectionType()))) {
                    summarySec = s;
                    break;
                }
            }
        }

        if (summarySec == null) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("SUMM_SECTION_MISSING")
                    .category(AssessmentCategory.PROFESSIONAL_SUMMARY)
                    .severity(AssessmentSeverity.INFO)
                    .title("No professional summary section found")
                    .message("A professional summary or career objective section was not detected.")
                    .recommendation("Consider adding a concise summary highlighting your primary strengths and career focus.")
                    .affectedSection("SUMMARY")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
        } else {
            String content = summarySec.getContent() != null ? summarySec.getContent().trim() : "";
            if (content.isEmpty()) {
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("SUMM_CONTENT_EMPTY")
                        .category(AssessmentCategory.PROFESSIONAL_SUMMARY)
                        .severity(AssessmentSeverity.WARNING)
                        .title("Summary section heading exists but contains no text")
                        .message("The summary heading was recognized, but the content block is empty.")
                        .recommendation("Add 2-3 sentences summarizing your career profile.")
                        .affectedSection("SUMMARY")
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
                recs.add(issue.getRecommendation());
                failed++;
            } else {
                int wordCount = content.split("\\s+").length;
                if (wordCount < 15) {
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("SUMM_TOO_BRIEF")
                            .category(AssessmentCategory.PROFESSIONAL_SUMMARY)
                            .severity(AssessmentSeverity.INFO)
                            .title("Summary is very brief")
                            .message("The summary contains only " + wordCount + " words.")
                            .recommendation("Expand your summary to 25-50 words outlining core accomplishments.")
                            .affectedSection("SUMMARY")
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                    bonusScore += 1;
                    passed++;
                } else {
                    bonusScore += 2; // Full bonus
                    passed++;
                }
            }
        }

        CategoryCompletenessStatus status = summarySec != null && summarySec.getContent() != null && !summarySec.getContent().isBlank()
                ? CategoryCompletenessStatus.COMPLETE : CategoryCompletenessStatus.PARTIALLY_COMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.PROFESSIONAL_SUMMARY)
                .categoryName(AssessmentCategory.PROFESSIONAL_SUMMARY.getDisplayName())
                .status(status)
                .score(bonusScore)
                .maxScore(2)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(summarySec != null ? "Summary section detected" : "Summary section optional")
                .build();
    }

    private CategoryAssessmentResult evaluateEmploymentHistory(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs,
            List<String> dataLimitations) {

        ExtractedExperienceProfileDto exp = ctx.getExperienceProfile();
        if (exp == null) {
            dataLimitations.add("Employment history extraction was unavailable during assessment");
            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                    .categoryName(AssessmentCategory.EMPLOYMENT_HISTORY.getDisplayName())
                    .status(CategoryCompletenessStatus.UNAVAILABLE)
                    .score(0)
                    .maxScore(30)
                    .passedRulesCount(0)
                    .failedRulesCount(0)
                    .skippedRulesCount(8)
                    .issuesCount(0)
                    .issues(Collections.emptyList())
                    .summary("Employment history extraction not yet performed for this version.")
                    .build();
        }

        List<QualityIssue> issues = new ArrayList<>();
        int score = 0;
        int passed = 0;
        int failed = 0;

        List<ExtractedExperienceRecordDto> records = exp.getRecords() != null ? exp.getRecords() : Collections.emptyList();

        if (records.isEmpty()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("EMP_RECORDS_EMPTY")
                    .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                    .severity(AssessmentSeverity.WARNING)
                    .title("No employment records detected")
                    .message("No structured job positions or career history entries could be extracted.")
                    .recommendation("Add work experience positions with company name, job title, and dates.")
                    .affectedSection("EXPERIENCE")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;

            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                    .categoryName(AssessmentCategory.EMPLOYMENT_HISTORY.getDisplayName())
                    .status(CategoryCompletenessStatus.INCOMPLETE)
                    .score(0)
                    .maxScore(30)
                    .passedRulesCount(0)
                    .failedRulesCount(failed)
                    .skippedRulesCount(0)
                    .issuesCount(issues.size())
                    .issues(issues)
                    .summary("0 employment records detected.")
                    .build();
        }

        score += 10; // At least 1 role extracted
        passed++;

        boolean allCompaniesValid = true;
        boolean allTitlesValid = true;
        boolean allDatesValid = true;
        boolean allBulletsValid = true;

        for (ExtractedExperienceRecordDto r : records) {
            if (r.getCompanyName() == null || r.getCompanyName().isBlank()) {
                allCompaniesValid = false;
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_COMPANY_MISSING")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.ERROR)
                        .title("Employer name missing in role")
                        .message("An employment entry (" + (r.getJobTitle() != null ? r.getJobTitle() : "Unnamed role") + ") lacks an identified company name.")
                        .recommendation("Ensure the company/organization name is clearly specified for each role.")
                        .affectedSection("EXPERIENCE")
                        .affectedRecordId(r.getRecordId())
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
                recs.add(issue.getRecommendation());
            }

            if (r.getJobTitle() == null || r.getJobTitle().isBlank()) {
                allTitlesValid = false;
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_TITLE_MISSING")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.ERROR)
                        .title("Job title missing in role")
                        .message("An employment entry at " + (r.getCompanyName() != null ? r.getCompanyName() : "organization") + " lacks a job title.")
                        .recommendation("Specify the role or position title.")
                        .affectedSection("EXPERIENCE")
                        .affectedRecordId(r.getRecordId())
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
                recs.add(issue.getRecommendation());
            }

            if (r.getStartDate() == null && r.getEndDate() == null && !r.isCurrent()) {
                allDatesValid = false;
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_DATE_MISSING")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.WARNING)
                        .title("Employment dates missing")
                        .message("No start or end dates detected for role at " + (r.getCompanyName() != null ? r.getCompanyName() : "organization") + ".")
                        .recommendation("Provide month and year of employment for each position.")
                        .affectedSection("EXPERIENCE")
                        .affectedRecordId(r.getRecordId())
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
            }

            if (r.getResponsibilities().isEmpty() && r.getAchievements().isEmpty()
                    && (r.getDescription() == null || r.getDescription().isBlank())) {
                allBulletsValid = false;
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_BULLETS_EMPTY")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.WARNING)
                        .title("Responsibilities / achievements missing in role")
                        .message("The role at " + (r.getCompanyName() != null ? r.getCompanyName() : "organization") + " contains no descriptive bullet points.")
                        .recommendation("Add 2-4 bullet points detailing specific responsibilities and achievements.")
                        .affectedSection("EXPERIENCE")
                        .affectedRecordId(r.getRecordId())
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
            }
        }

        if (allCompaniesValid) { score += 5; passed++; } else { failed++; }
        if (allTitlesValid) { score += 5; passed++; } else { failed++; }
        if (allDatesValid) { score += 5; passed++; } else { failed++; }
        if (allBulletsValid) { score += 5; passed++; } else { failed++; }

        // Evaluate Module 11 Timeline Intelligence findings
        ResumeEmploymentTimelineProfileDto timeline = ctx.getTimelineProfile();
        if (timeline != null) {
            int excludedCount = timeline.getExcludedRolesCount() > 0 ? timeline.getExcludedRolesCount()
                    : (timeline.getExcludedRoles() != null ? timeline.getExcludedRoles().size() : 0);
            if (excludedCount > 0) {
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_DATE_INVALID")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.ERROR)
                        .title("Invalid or unparseable employment dates detected")
                        .message(excludedCount + " role(s) had invalid, inverted, or missing dates excluded from timeline calculations.")
                        .recommendation("Review and correct inverted or unparseable date ranges.")
                        .affectedSection("EXPERIENCE")
                        .userActionable(true)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
                recs.add(issue.getRecommendation());
                failed++;
            }

            int overlapCount = timeline.getOverlapsCount() > 0 ? timeline.getOverlapsCount()
                    : (timeline.getOverlaps() != null ? timeline.getOverlaps().size() : 0);
            if (overlapCount > 0) {
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_OVERLAP_DETECTED")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.INFO)
                        .title("Overlapping employment periods detected")
                        .message("The candidate held " + overlapCount + " concurrent position(s).")
                        .recommendation("Ensure overlapping dates reflect intended simultaneous or freelance engagements.")
                        .affectedSection("EXPERIENCE")
                        .userActionable(false)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
            }

            int gapCount = timeline.getGapsCount() > 0 ? timeline.getGapsCount()
                    : (timeline.getGaps() != null ? timeline.getGaps().size() : 0);
            if (gapCount > 0) {
                QualityIssue issue = QualityIssue.builder()
                        .ruleCode("EMP_GAP_DETECTED")
                        .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                        .severity(AssessmentSeverity.INFO)
                        .title("Career timeline gap detected")
                        .message(gapCount + " gap(s) between consecutive employment periods were detected.")
                        .recommendation("Verify all relevant employment, education, or sabbatical intervals are recorded.")
                        .affectedSection("EXPERIENCE")
                        .userActionable(false)
                        .build();
                issues.add(issue);
                allIssues.add(issue);
            }
        }

        CategoryCompletenessStatus status;
        if (score >= 25) status = CategoryCompletenessStatus.COMPLETE;
        else if (score >= 15) status = CategoryCompletenessStatus.PARTIALLY_COMPLETE;
        else status = CategoryCompletenessStatus.INCOMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.EMPLOYMENT_HISTORY)
                .categoryName(AssessmentCategory.EMPLOYMENT_HISTORY.getDisplayName())
                .status(status)
                .score(score)
                .maxScore(30)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(records.size() + " positions evaluated across employment history.")
                .build();
    }

    private CategoryAssessmentResult evaluateSkills(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs,
            List<String> dataLimitations) {

        ResumeSkillCanonicalizationProfileDto skills = ctx.getSkillsProfile();
        if (skills == null) {
            dataLimitations.add("Skill canonicalization was unavailable during assessment");
            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.SKILLS)
                    .categoryName(AssessmentCategory.SKILLS.getDisplayName())
                    .status(CategoryCompletenessStatus.UNAVAILABLE)
                    .score(0)
                    .maxScore(20)
                    .passedRulesCount(0)
                    .failedRulesCount(0)
                    .skippedRulesCount(4)
                    .issuesCount(0)
                    .issues(Collections.emptyList())
                    .summary("Skill canonicalization not yet performed for this version.")
                    .build();
        }

        List<QualityIssue> issues = new ArrayList<>();
        int score = 0;
        int passed = 0;
        int failed = 0;

        int canonicalCount = skills.getCanonicalSkillsCount();
        if (canonicalCount == 0 && (skills.getCanonicalSkills() != null)) {
            canonicalCount = skills.getCanonicalSkills().size();
        }

        if (canonicalCount == 0 && (skills.getUnrecognizedSkills() == null || skills.getUnrecognizedSkills().isEmpty())) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("SKILL_NONE_EXTRACTED")
                    .category(AssessmentCategory.SKILLS)
                    .severity(AssessmentSeverity.WARNING)
                    .title("No technical or professional skills extracted")
                    .message("Zero explicit skills could be extracted or recognized from the resume.")
                    .recommendation("Add a dedicated Skills section explicitly listing technical competencies, languages, and tools.")
                    .affectedSection("SKILLS")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        } else {
            score += 10;
            passed++;

            if (canonicalCount >= 3) {
                score += 5;
                passed++;
            } else {
                failed++;
            }

            if (canonicalCount >= 5) {
                score += 5;
                passed++;
            } else {
                failed++;
            }
        }

        if (skills.getAmbiguousSkills() != null && !skills.getAmbiguousSkills().isEmpty()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("SKILL_AMBIGUOUS_DETECTED")
                    .category(AssessmentCategory.SKILLS)
                    .severity(AssessmentSeverity.INFO)
                    .title("Ambiguous skill acronyms or terms detected")
                    .message(skills.getAmbiguousSkills().size() + " term(s) matched multiple candidate taxonomy items.")
                    .recommendation("Clarify ambiguous abbreviations (e.g. state 'Amazon Web Services' rather than standalone 'AS').")
                    .affectedSection("SKILLS")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
        }

        if (skills.getUnrecognizedSkills() != null && !skills.getUnrecognizedSkills().isEmpty()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("SKILL_UNRECOGNIZED_TERMS")
                    .category(AssessmentCategory.SKILLS)
                    .severity(AssessmentSeverity.INFO)
                    .title("Unrecognized skill terms detected")
                    .message(skills.getUnrecognizedSkills().size() + " term(s) could not be mapped to the canonical taxonomy.")
                    .recommendation("Ensure industry-standard spelling for technical skills.")
                    .affectedSection("SKILLS")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
        }

        CategoryCompletenessStatus status;
        if (score >= 18) status = CategoryCompletenessStatus.COMPLETE;
        else if (score >= 10) status = CategoryCompletenessStatus.PARTIALLY_COMPLETE;
        else status = CategoryCompletenessStatus.INCOMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.SKILLS)
                .categoryName(AssessmentCategory.SKILLS.getDisplayName())
                .status(status)
                .score(score)
                .maxScore(20)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(canonicalCount + " canonical skills recognized.")
                .build();
    }

    private CategoryAssessmentResult evaluateEducation(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs,
            List<String> dataLimitations) {

        ExtractedQualificationsProfileDto qual = ctx.getQualificationsProfile();
        if (qual == null) {
            dataLimitations.add("Education extraction was unavailable during assessment");
            return CategoryAssessmentResult.builder()
                    .category(AssessmentCategory.EDUCATION)
                    .categoryName(AssessmentCategory.EDUCATION.getDisplayName())
                    .status(CategoryCompletenessStatus.UNAVAILABLE)
                    .score(0)
                    .maxScore(15)
                    .passedRulesCount(0)
                    .failedRulesCount(0)
                    .skippedRulesCount(3)
                    .issuesCount(0)
                    .issues(Collections.emptyList())
                    .summary("Qualifications extraction not yet performed for this version.")
                    .build();
        }

        List<QualityIssue> issues = new ArrayList<>();
        int score = 0;
        int passed = 0;
        int failed = 0;

        List<ExtractedEducationRecordDto> eduList = qual.getEducationRecords() != null ? qual.getEducationRecords() : Collections.emptyList();

        if (eduList.isEmpty()) {
            QualityIssue issue = QualityIssue.builder()
                    .ruleCode("EDU_RECORDS_EMPTY")
                    .category(AssessmentCategory.EDUCATION)
                    .severity(AssessmentSeverity.INFO)
                    .title("No formal education records detected")
                    .message("No degree or university educational records were extracted.")
                    .recommendation("Include degrees, diplomas, colleges, or formal education credentials.")
                    .affectedSection("EDUCATION")
                    .userActionable(true)
                    .build();
            issues.add(issue);
            allIssues.add(issue);
            recs.add(issue.getRecommendation());
            failed++;
        } else {
            score += 7; // Education present
            passed++;

            boolean allDegrees = true;
            boolean allInstitutions = true;

            for (ExtractedEducationRecordDto e : eduList) {
                if (e.getQualification() == null || e.getQualification().isBlank()) {
                    allDegrees = false;
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("EDU_DEGREE_MISSING")
                            .category(AssessmentCategory.EDUCATION)
                            .severity(AssessmentSeverity.WARNING)
                            .title("Degree or qualification unstated")
                            .message("An education entry missing degree name at " + (e.getInstitution() != null ? e.getInstitution() : "institution") + ".")
                            .recommendation("Ensure the degree or qualification (e.g. B.S. Computer Science) is explicitly listed.")
                            .affectedSection("EDUCATION")
                            .affectedRecordId(e.getInstitution())
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }

                if (e.getInstitution() == null || e.getInstitution().isBlank()) {
                    allInstitutions = false;
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("EDU_INSTITUTION_MISSING")
                            .category(AssessmentCategory.EDUCATION)
                            .severity(AssessmentSeverity.WARNING)
                            .title("Educational institution name missing")
                            .message("An education entry lacks the university, college, or school name.")
                            .recommendation("Specify the institution name for every education entry.")
                            .affectedSection("EDUCATION")
                            .affectedRecordId(e.getQualification())
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }
            }

            if (allDegrees) { score += 4; passed++; } else { failed++; }
            if (allInstitutions) { score += 4; passed++; } else { failed++; }
        }

        CategoryCompletenessStatus status;
        if (score >= 14) status = CategoryCompletenessStatus.COMPLETE;
        else if (score >= 7) status = CategoryCompletenessStatus.PARTIALLY_COMPLETE;
        else status = CategoryCompletenessStatus.INCOMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.EDUCATION)
                .categoryName(AssessmentCategory.EDUCATION.getDisplayName())
                .status(status)
                .score(score)
                .maxScore(15)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(eduList.size() + " education entry(ies) evaluated.")
                .build();
    }

    private CategoryAssessmentResult evaluateCertifications(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs) {

        ExtractedQualificationsProfileDto qual = ctx.getQualificationsProfile();
        List<ExtractedCertificationRecordDto> certs = (qual != null && qual.getCertifications() != null)
                ? qual.getCertifications() : Collections.emptyList();

        List<QualityIssue> issues = new ArrayList<>();
        int bonus = 0;
        int passed = 0;
        int failed = 0;

        if (!certs.isEmpty()) {
            boolean allNames = true;
            for (ExtractedCertificationRecordDto c : certs) {
                if (c.getName() == null || c.getName().isBlank()) {
                    allNames = false;
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("CERT_NAME_MISSING")
                            .category(AssessmentCategory.CERTIFICATIONS)
                            .severity(AssessmentSeverity.WARNING)
                            .title("Certification name missing")
                            .message("A certification entry lacks a credential name.")
                            .recommendation("Provide the full certification name.")
                            .affectedSection("CERTIFICATIONS")
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }
            }
            if (allNames) {
                bonus += 2;
                passed++;
            } else {
                failed++;
            }
        }

        CategoryCompletenessStatus status = certs.isEmpty()
                ? CategoryCompletenessStatus.PARTIALLY_COMPLETE : CategoryCompletenessStatus.COMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.CERTIFICATIONS)
                .categoryName(AssessmentCategory.CERTIFICATIONS.getDisplayName())
                .status(status)
                .score(bonus)
                .maxScore(2)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(certs.size() + " certification(s) detected.")
                .build();
    }

    private CategoryAssessmentResult evaluateProjects(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs) {

        ExtractedQualificationsProfileDto qual = ctx.getQualificationsProfile();
        List<ExtractedProjectRecordDto> projs = (qual != null && qual.getProjects() != null)
                ? qual.getProjects() : Collections.emptyList();

        List<QualityIssue> issues = new ArrayList<>();
        int bonus = 0;
        int passed = 0;
        int failed = 0;

        if (!projs.isEmpty()) {
            boolean allTitles = true;
            for (ExtractedProjectRecordDto p : projs) {
                if (p.getName() == null || p.getName().isBlank()) {
                    allTitles = false;
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("PROJ_NAME_MISSING")
                            .category(AssessmentCategory.PROJECTS)
                            .severity(AssessmentSeverity.WARNING)
                            .title("Project name / title missing")
                            .message("A project entry lacks a clear title.")
                            .recommendation("Provide a descriptive title for each project.")
                            .affectedSection("PROJECTS")
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }

                if ((p.getDescription() == null || p.getDescription().isBlank())
                        && (p.getTechnologies() == null || p.getTechnologies().isEmpty())) {
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("PROJ_DESC_EMPTY")
                            .category(AssessmentCategory.PROJECTS)
                            .severity(AssessmentSeverity.INFO)
                            .title("Project description / tech stack missing")
                            .message("Project '" + (p.getName() != null ? p.getName() : "Unnamed") + "' has no description or technologies listed.")
                            .recommendation("Include a brief description of the project problem, solution, and technologies.")
                            .affectedSection("PROJECTS")
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }
            }
            if (allTitles) {
                bonus += 2;
                passed++;
            } else {
                failed++;
            }
        }

        CategoryCompletenessStatus status = projs.isEmpty()
                ? CategoryCompletenessStatus.PARTIALLY_COMPLETE : CategoryCompletenessStatus.COMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.PROJECTS)
                .categoryName(AssessmentCategory.PROJECTS.getDisplayName())
                .status(status)
                .score(bonus)
                .maxScore(2)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(projs.size() + " project(s) detected.")
                .build();
    }

    private CategoryAssessmentResult evaluateLanguages(
            ResumeQualityAssessmentContext ctx,
            List<QualityIssue> allIssues,
            List<String> recs) {

        ExtractedQualificationsProfileDto qual = ctx.getQualificationsProfile();
        List<ExtractedLanguageRecordDto> langs = (qual != null && qual.getLanguages() != null)
                ? qual.getLanguages() : Collections.emptyList();

        List<QualityIssue> issues = new ArrayList<>();
        int bonus = 0;
        int passed = 0;
        int failed = 0;

        if (!langs.isEmpty()) {
            boolean allValid = true;
            for (ExtractedLanguageRecordDto l : langs) {
                if (l.getLanguage() == null || l.getLanguage().isBlank()) {
                    allValid = false;
                    QualityIssue issue = QualityIssue.builder()
                            .ruleCode("LANG_NAME_MISSING")
                            .category(AssessmentCategory.LANGUAGES)
                            .severity(AssessmentSeverity.WARNING)
                            .title("Language name missing")
                            .message("A language entry lacks an identified language name.")
                            .recommendation("Specify the language name clearly.")
                            .affectedSection("LANGUAGES")
                            .userActionable(true)
                            .build();
                    issues.add(issue);
                    allIssues.add(issue);
                }
            }
            if (allValid) {
                bonus += 2;
                passed++;
            } else {
                failed++;
            }
        }

        CategoryCompletenessStatus status = langs.isEmpty()
                ? CategoryCompletenessStatus.PARTIALLY_COMPLETE : CategoryCompletenessStatus.COMPLETE;

        return CategoryAssessmentResult.builder()
                .category(AssessmentCategory.LANGUAGES)
                .categoryName(AssessmentCategory.LANGUAGES.getDisplayName())
                .status(status)
                .score(bonus)
                .maxScore(2)
                .passedRulesCount(passed)
                .failedRulesCount(failed)
                .skippedRulesCount(0)
                .issuesCount(issues.size())
                .issues(issues)
                .summary(langs.size() + " language(s) detected.")
                .build();
    }
}
