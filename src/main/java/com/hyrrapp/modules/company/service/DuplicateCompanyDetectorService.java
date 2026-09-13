package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DuplicateCompanyDetectorService {

    private final CompanyRepository companyRepository;

    @Data
    @Builder
    public static class DuplicateCheckResult {
        private DuplicateCheckStatus status;
        private String matchedField;
        private String matchedDetails;
    }

    public DuplicateCheckResult evaluateDuplicate(String name, String domain, String website, String registrationNo, String taxId) {
        String normalizedName = normalizeCompanyName(name);
        String normalizedDomain = normalizeDomain(domain != null && !domain.isBlank() ? domain : extractDomainFromUrl(website));

        List<Company> allCompanies = companyRepository.findAll();

        for (Company existing : allCompanies) {
            // 1. Confirmed Match by Registration No or Tax ID
            if (registrationNo != null && !registrationNo.isBlank() && registrationNo.equalsIgnoreCase(existing.getBusinessRegistrationNo())) {
                return DuplicateCheckResult.builder()
                        .status(DuplicateCheckStatus.CONFIRMED_MATCH)
                        .matchedField("business_registration_no")
                        .matchedDetails("Exact match found on Business Registration Number")
                        .build();
            }

            if (taxId != null && !taxId.isBlank() && taxId.equalsIgnoreCase(existing.getTaxIdEin())) {
                return DuplicateCheckResult.builder()
                        .status(DuplicateCheckStatus.CONFIRMED_MATCH)
                        .matchedField("tax_id")
                        .matchedDetails("Exact match found on Tax / EIN Identifier")
                        .build();
            }

            // 2. Confirmed Match by Exact Domain
            if (normalizedDomain != null && !normalizedDomain.isBlank()) {
                String existingDomain = normalizeDomain(existing.getDomain());
                if (normalizedDomain.equalsIgnoreCase(existingDomain)) {
                    return DuplicateCheckResult.builder()
                            .status(DuplicateCheckStatus.CONFIRMED_MATCH)
                            .matchedField("domain")
                            .matchedDetails("Exact domain match found with an active organization (" + existingDomain + ")")
                            .build();
                }
            }

            // 3. Possible Match by Normalized Name
            if (normalizedName != null && !normalizedName.isBlank()) {
                String existingNormalizedName = normalizeCompanyName(existing.getName());
                if (normalizedName.equalsIgnoreCase(existingNormalizedName) ||
                    (existing.getLegalRegisteredName() != null && normalizedName.equalsIgnoreCase(normalizeCompanyName(existing.getLegalRegisteredName())))) {
                    return DuplicateCheckResult.builder()
                            .status(DuplicateCheckStatus.POSSIBLE_MATCH)
                            .matchedField("name")
                            .matchedDetails("Company name closely matches existing company '" + existing.getName() + "'")
                            .build();
                }
            }
        }

        return DuplicateCheckResult.builder()
                .status(DuplicateCheckStatus.NO_MATCH)
                .matchedField(null)
                .matchedDetails("No matching existing organizations found")
                .build();
    }

    public String normalizeCompanyName(String name) {
        if (name == null) return "";
        return name.toLowerCase()
                .replaceAll("(?i)\\b(inc|incorporated|corp|corporation|llc|ltd|limited|pvt|private|co|company|gmbh|plc)\\b", "")
                .replaceAll("[^a-z0-9]", "")
                .trim();
    }

    public String normalizeDomain(String domain) {
        if (domain == null) return "";
        String cleaned = domain.toLowerCase().trim();
        cleaned = cleaned.replaceFirst("^https?://", "");
        cleaned = cleaned.replaceFirst("^www\\.", "");
        int slashIdx = cleaned.indexOf('/');
        if (slashIdx != -1) {
            cleaned = cleaned.substring(0, slashIdx);
        }
        return cleaned;
    }

    public String extractDomainFromUrl(String url) {
        return normalizeDomain(url);
    }
}
