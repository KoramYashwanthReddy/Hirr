package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyDuplicateDetectionEngine {

    private final CompanyRepository companyRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationDocumentRepository documentRepository;

    private static final Set<VerificationCaseStatus> ACTIVE_CASE_STATUSES = Set.of(
            VerificationCaseStatus.SUBMITTED,
            VerificationCaseStatus.UNDER_REVIEW,
            VerificationCaseStatus.CHANGES_REQUESTED,
            VerificationCaseStatus.ACTION_REQUIRED,
            VerificationCaseStatus.DOCUMENTS_REQUIRED,
            VerificationCaseStatus.FINAL_REVIEW
    );

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DetectionResult {
        private DuplicateMatchConfidence confidence;
        private DuplicateCheckStatus legacyStatus;
        private Double matchScore;
        private String matchedField;
        private List<String> matchReasons;
        private Company matchedCompany;
        private CompanyVerificationCase matchedCase;
        private VerificationDocument matchedDocument;
        private boolean canProceed;
        private String safeWarningMessage;
    }

    /**
     * Executes multi-factor duplicate detection across exact identifiers,
     * active cases, document cryptographic hashes, domains, and normalized names.
     */
    @Transactional(readOnly = true)
    public DetectionResult evaluateCandidate(
            String candidateName,
            String candidateDomain,
            String candidateWebsite,
            String registrationNo,
            String taxId,
            String country,
            String address,
            Long excludeCompanyId,
            List<String> documentChecksums) {

        String normName = normalizeCompanyName(candidateName);
        String normDomain = normalizeDomain(candidateDomain != null && !candidateDomain.isBlank()
                ? candidateDomain : extractDomainFromUrl(candidateWebsite));
        String normRegNo = normalizeIdentifier(registrationNo);
        String normTaxId = normalizeIdentifier(taxId);

        List<String> reasons = new ArrayList<>();
        double score = 0.0;
        Company matchedCompany = null;
        CompanyVerificationCase matchedCase = null;
        VerificationDocument matchedDoc = null;
        String matchedField = null;

        // 1. EXACT LEGAL IDENTIFIER MATCH (GSTIN / CIN / Registration Number / EIN)
        if (normRegNo != null && !normRegNo.isBlank()) {
            List<Company> conflicting = excludeCompanyId != null
                    ? companyRepository.findConflictingRegistrationNo(excludeCompanyId, normRegNo)
                    : companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(normRegNo)
                            .or(() -> companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(registrationNo.trim()))
                            .map(List::of).orElse(List.of());

            if (!conflicting.isEmpty()) {
                matchedCompany = conflicting.get(0);
                matchedField = "business_registration_no";
                score += 50.0;
                reasons.add("Exact match found on Business Registration Number: '" + normRegNo + "'");
            }
        }

        if (matchedCompany == null && normTaxId != null && !normTaxId.isBlank()) {
            List<Company> conflicting = excludeCompanyId != null
                    ? companyRepository.findConflictingTaxId(excludeCompanyId, normTaxId)
                    : companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(normTaxId)
                            .or(() -> companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(taxId.trim()))
                            .map(List::of).orElse(List.of());

            if (!conflicting.isEmpty()) {
                matchedCompany = conflicting.get(0);
                matchedField = "tax_id";
                score += 50.0;
                reasons.add("Exact match found on Tax / EIN Identifier: '" + normTaxId + "'");
            }
        }

        // 2. EXISTING ACTIVE VERIFICATION CASE MATCH
        if (matchedCompany != null) {
            Optional<CompanyVerificationCase> activeCaseOpt = caseRepository
                    .findFirstByCompanyIdAndStatusIn(matchedCompany.getId(), ACTIVE_CASE_STATUSES);
            if (activeCaseOpt.isPresent()) {
                matchedCase = activeCaseOpt.get();
                score += 40.0;
                reasons.add("An active verification case (" + matchedCase.getCaseNumber()
                        + ") is currently open for the matched company");
            }
        }

        // 3. CRYPTOGRAPHIC DOCUMENT DIGEST MATCH (SHA-256)
        if (documentChecksums != null && !documentChecksums.isEmpty()) {
            List<String> cleanChecksums = documentChecksums.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .toList();

            if (!cleanChecksums.isEmpty()) {
                List<VerificationDocument> matchingDocs = documentRepository
                        .findByChecksumInAndVerificationCaseCompanyIdNot(cleanChecksums, excludeCompanyId != null ? excludeCompanyId : -1L);

                if (!matchingDocs.isEmpty()) {
                    matchedDoc = matchingDocs.get(0);
                    score += 35.0;
                    if (matchedCompany == null && matchedDoc.getVerificationCase() != null) {
                        matchedCompany = matchedDoc.getVerificationCase().getCompany();
                        matchedCase = matchedDoc.getVerificationCase();
                    }
                    if (matchedField == null) matchedField = "document_checksum";
                    reasons.add("Cryptographic document checksum matches evidence submitted in case: "
                            + (matchedDoc.getVerificationCase() != null ? matchedDoc.getVerificationCase().getCaseNumber() : "N/A"));
                }
            }
        }

        // 4. CORPORATE DOMAIN MATCH
        if (normDomain != null && !normDomain.isBlank()) {
            Optional<Company> domainCompOpt = companyRepository.findFirstByDomainIgnoreCaseAndDeletedFalse(normDomain);
            if (domainCompOpt.isPresent() && (excludeCompanyId == null || !domainCompOpt.get().getId().equals(excludeCompanyId))) {
                Company domainComp = domainCompOpt.get();
                score += 20.0;
                if (matchedCompany == null) {
                    matchedCompany = domainComp;
                    matchedField = "domain";
                }
                reasons.add("Corporate website domain matches an existing organization (" + normDomain + ")");
            }
        }

        // 5. NORMALIZED COMPANY NAME MATCH & SIMILARITY
        if (normName != null && !normName.isBlank()) {
            List<Company> exactNameMatches = companyRepository.findAllByNameIgnoreCase(candidateName.trim());
            boolean exactNameFound = exactNameMatches.stream()
                    .anyMatch(c -> excludeCompanyId == null || !c.getId().equals(excludeCompanyId));

            if (exactNameFound) {
                score += 30.0;
                if (matchedCompany == null) {
                    matchedCompany = exactNameMatches.get(0);
                    matchedField = "name";
                }
                reasons.add("Company name exactly matches registered entity name");
            } else if (matchedCompany != null) {
                String existingNormName = normalizeCompanyName(matchedCompany.getName());
                double similarity = calculateStringSimilarity(normName, existingNormName);
                if (similarity >= 0.80) {
                    score += 20.0;
                    reasons.add("Normalized company name is strongly similar (" + Math.round(similarity * 100) + "%) to existing organization");
                }
            }
        }

        // Cap score at 100.0
        score = Math.min(100.0, score);

        // Classify match
        DuplicateMatchConfidence confidence;
        DuplicateCheckStatus legacyStatus;
        boolean canProceed;
        String safeWarningMessage;

        if (matchedCase != null && ACTIVE_CASE_STATUSES.contains(matchedCase.getStatus())) {
            confidence = DuplicateMatchConfidence.EXACT_ACTIVE_CASE_MATCH;
            legacyStatus = DuplicateCheckStatus.CONFIRMED_MATCH;
            canProceed = false;
            safeWarningMessage = "An active verification application is already in progress for this organization. Please resume your existing application.";
        } else if (matchedField != null && (matchedField.equals("business_registration_no") || matchedField.equals("tax_id"))) {
            confidence = DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH;
            legacyStatus = DuplicateCheckStatus.CONFIRMED_MATCH;
            canProceed = false;
            safeWarningMessage = "A company with this official registration identifier already exists. If this is your organization, sign in to your existing account or contact support.";
        } else if (matchedDoc != null) {
            confidence = DuplicateMatchConfidence.EXACT_DOCUMENT_MATCH;
            legacyStatus = DuplicateCheckStatus.CONFIRMED_MATCH;
            canProceed = false;
            safeWarningMessage = "The uploaded verification evidence document is already attached to another application. Review your documentation before submitting.";
        } else if (score >= 45.0) {
            confidence = DuplicateMatchConfidence.STRONG_MATCH;
            legacyStatus = DuplicateCheckStatus.POSSIBLE_MATCH;
            canProceed = true;
            safeWarningMessage = "Similar organization records exist on the platform. Your application will be reviewed carefully by our verification team.";
        } else if (score >= 20.0) {
            confidence = DuplicateMatchConfidence.POSSIBLE_MATCH;
            legacyStatus = DuplicateCheckStatus.POSSIBLE_MATCH;
            canProceed = true;
            safeWarningMessage = "A company with a similar name or domain exists. You may proceed, but additional verification evidence may be requested.";
        } else {
            confidence = DuplicateMatchConfidence.NO_MATCH;
            legacyStatus = DuplicateCheckStatus.NO_MATCH;
            canProceed = true;
            safeWarningMessage = null;
        }

        return DetectionResult.builder()
                .confidence(confidence)
                .legacyStatus(legacyStatus)
                .matchScore(score)
                .matchedField(matchedField)
                .matchReasons(reasons)
                .matchedCompany(matchedCompany)
                .matchedCase(matchedCase)
                .matchedDocument(matchedDoc)
                .canProceed(canProceed)
                .safeWarningMessage(safeWarningMessage)
                .build();
    }

    public String normalizeIdentifier(String raw) {
        if (raw == null) return null;
        String cleaned = raw.toUpperCase().replaceAll("[\\s\\-_/]", "").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    public String normalizeCompanyName(String name) {
        if (name == null) return "";
        return name.toLowerCase()
                .replaceAll("(?i)\\b(inc|incorporated|corp|corporation|llc|ltd|limited|pvt|private|co|company|gmbh|plc|llp)\\b", "")
                .replaceAll("[^a-z0-9]", "")
                .trim();
    }

    public String normalizeDomain(String domain) {
        if (domain == null) return "";
        String cleaned = domain.toLowerCase().trim();
        cleaned = cleaned.replaceFirst("^https?://", "");
        cleaned = cleaned.replaceFirst("^www\\.", "");
        int slashIdx = cleaned.indexOf('/');
        if (slashIdx != -1) cleaned = cleaned.substring(0, slashIdx);
        int colonIdx = cleaned.indexOf(':');
        if (colonIdx != -1) cleaned = cleaned.substring(0, colonIdx);
        return cleaned;
    }

    public String extractDomainFromUrl(String url) {
        return normalizeDomain(url);
    }

    public double calculateStringSimilarity(String s1, String s2) {
        if (s1 == null || s2 == null) return 0.0;
        if (s1.equals(s2)) return 1.0;
        int maxLen = Math.max(s1.length(), s2.length());
        if (maxLen == 0) return 1.0;
        int distance = computeLevenshteinDistance(s1, s2);
        return 1.0 - ((double) distance / maxLen);
    }

    private int computeLevenshteinDistance(String s1, String s2) {
        int[] costs = new int[s2.length() + 1];
        for (int j = 0; j <= s2.length(); j++) costs[j] = j;
        for (int i = 1; i <= s1.length(); i++) {
            costs[0] = i;
            int nw = i - 1;
            for (int j = 1; j <= s2.length(); j++) {
                int cj = Math.min(1 + Math.min(costs[j], costs[j - 1]),
                        s1.charAt(i - 1) == s2.charAt(j - 1) ? nw : nw + 1);
                nw = costs[j];
                costs[j] = cj;
            }
        }
        return costs[s2.length()];
    }
}
