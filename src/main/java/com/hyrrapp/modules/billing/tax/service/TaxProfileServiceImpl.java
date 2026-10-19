package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.domain.exception.TaxConfigurationException;
import com.hyrrapp.modules.billing.dto.tax.TaxProfileRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxProfileResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.TaxProfileRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaxProfileServiceImpl implements TaxProfileService {

    private final TaxProfileRepository taxProfileRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    private static final Pattern GSTIN_PATTERN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");
    private static final Pattern VAT_PATTERN = Pattern.compile("^[A-Z]{2}[0-9A-Z]{2,12}$");
    private static final Pattern US_EIN_PATTERN = Pattern.compile("^[0-9]{2}-?[0-9]{7}$");

    @Override
    @Transactional(readOnly = true)
    public TaxProfileResponseDto getTaxProfile(Long billingAccountId, Authentication auth) {
        BillingAccountEntity account = billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);

        TaxProfileEntity profile = taxProfileRepository.findByBillingAccountId(account.getId())
                .orElseGet(() -> createDefaultProfile(account));

        return toDto(profile);
    }

    @Override
    @Transactional
    public TaxProfileResponseDto updateTaxProfile(Long billingAccountId, TaxProfileRequestDto request, Authentication auth) {
        BillingAccountEntity account = billingOwnershipGuard.assertCanManageBillingAccount(auth, billingAccountId);

        // Validation
        String countryCode = request.getCountryCode().trim().toUpperCase();
        String taxId = (request.getTaxId() != null) ? request.getTaxId().trim() : null;
        TaxRegistrationStatus regStatus = TaxRegistrationStatus.UNVERIFIED;
        String verificationNotes = null;
        LocalDateTime verifiedAt = null;

        if (taxId != null && !taxId.isBlank()) {
            boolean isValidFormat = validateTaxIdFormat(countryCode, taxId);
            if (!isValidFormat) {
                throw new TaxConfigurationException("Tax registration number '" + taxId + "' is not in a valid format for country " + countryCode);
            }
            regStatus = TaxRegistrationStatus.VERIFIED;
            verificationNotes = "Tax ID format verified for country " + countryCode;
            verifiedAt = LocalDateTime.now();
        }

        TaxCustomerClassification classification = request.getCustomerClassification();
        if (classification == null) {
            classification = (regStatus == TaxRegistrationStatus.VERIFIED) 
                    ? TaxCustomerClassification.BUSINESS_B2B 
                    : TaxCustomerClassification.INDIVIDUAL_B2C;
        }

        TaxProfileEntity profile = taxProfileRepository.findByBillingAccountId(account.getId())
                .orElseGet(() -> TaxProfileEntity.builder()
                        .billingAccountId(account.getId())
                        .companyId(account.getCompanyId())
                        .userId(account.getUserId())
                        .build());

        profile.setLegalName(request.getLegalName().trim());
        profile.setCountryCode(countryCode);
        profile.setStateRegionCode(request.getStateRegionCode() != null ? request.getStateRegionCode().trim().toUpperCase() : null);
        profile.setCity(request.getCity());
        profile.setPostalCode(request.getPostalCode());
        profile.setAddressLine1(request.getAddressLine1());
        profile.setAddressLine2(request.getAddressLine2());
        profile.setTaxId(taxId);
        profile.setTaxIdType(request.getTaxIdType() != null ? request.getTaxIdType().trim() : "STANDARD");
        profile.setTaxRegistrationStatus(regStatus);
        profile.setCustomerClassification(classification);
        profile.setExemptionCertificateNumber(request.getExemptionCertificateNumber());
        profile.setExemptionReason(request.getExemptionReason());
        profile.setVerificationNotes(verificationNotes);
        profile.setVerifiedAt(verifiedAt);

        TaxProfileEntity saved = taxProfileRepository.save(profile);
        log.info("Updated tax profile for billing account {}: country={}, classification={}, status={}", 
                account.getId(), saved.getCountryCode(), saved.getCustomerClassification(), saved.getTaxRegistrationStatus());

        return toDto(saved);
    }

    @Override
    @Transactional
    public TaxProfileResponseDto verifyTaxRegistration(Long billingAccountId, Authentication auth) {
        BillingAccountEntity account = billingOwnershipGuard.assertCanManageBillingAccount(auth, billingAccountId);

        TaxProfileEntity profile = taxProfileRepository.findByBillingAccountId(account.getId())
                .orElseThrow(() -> new TaxConfigurationException("No tax profile found to verify for billing account " + billingAccountId));

        if (profile.getTaxId() == null || profile.getTaxId().isBlank()) {
            profile.setTaxRegistrationStatus(TaxRegistrationStatus.UNVERIFIED);
            profile.setVerificationNotes("No tax ID provided");
            profile.setVerifiedAt(null);
        } else {
            boolean valid = validateTaxIdFormat(profile.getCountryCode(), profile.getTaxId());
            if (valid) {
                profile.setTaxRegistrationStatus(TaxRegistrationStatus.VERIFIED);
                profile.setVerificationNotes("Re-verification passed format compliance check");
                profile.setVerifiedAt(LocalDateTime.now());
            } else {
                profile.setTaxRegistrationStatus(TaxRegistrationStatus.REJECTED);
                profile.setVerificationNotes("Format check failed during verification");
                profile.setVerifiedAt(null);
            }
        }

        TaxProfileEntity updated = taxProfileRepository.save(profile);
        return toDto(updated);
    }

    private boolean validateTaxIdFormat(String countryCode, String taxId) {
        if (taxId == null || taxId.isBlank()) return false;
        String cleanTaxId = taxId.trim().toUpperCase();

        if ("IN".equalsIgnoreCase(countryCode)) {
            return GSTIN_PATTERN.matcher(cleanTaxId).matches();
        } else if ("US".equalsIgnoreCase(countryCode)) {
            return US_EIN_PATTERN.matcher(cleanTaxId).matches();
        } else if ("GB".equalsIgnoreCase(countryCode) || "DE".equalsIgnoreCase(countryCode) || "FR".equalsIgnoreCase(countryCode)) {
            return VAT_PATTERN.matcher(cleanTaxId).matches();
        }

        // Generic alphanumeric length between 5 and 30
        return cleanTaxId.length() >= 5 && cleanTaxId.length() <= 30;
    }

    private TaxProfileEntity createDefaultProfile(BillingAccountEntity account) {
        return TaxProfileEntity.builder()
                .billingAccountId(account.getId())
                .companyId(account.getCompanyId())
                .userId(account.getUserId())
                .legalName(account.getBillingName() != null ? account.getBillingName() : "Customer " + account.getId())
                .countryCode("IN")
                .stateRegionCode("TG")
                .taxRegistrationStatus(TaxRegistrationStatus.UNVERIFIED)
                .customerClassification(account.getAccountType() == BillingAccountType.COMPANY 
                        ? TaxCustomerClassification.BUSINESS_B2B 
                        : TaxCustomerClassification.INDIVIDUAL_B2C)
                .build();
    }

    private TaxProfileResponseDto toDto(TaxProfileEntity entity) {
        return TaxProfileResponseDto.builder()
                .id(entity.getId())
                .billingAccountId(entity.getBillingAccountId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .legalName(entity.getLegalName())
                .countryCode(entity.getCountryCode())
                .stateRegionCode(entity.getStateRegionCode())
                .city(entity.getCity())
                .postalCode(entity.getPostalCode())
                .addressLine1(entity.getAddressLine1())
                .addressLine2(entity.getAddressLine2())
                .maskedTaxId(maskTaxId(entity.getTaxId()))
                .taxIdType(entity.getTaxIdType())
                .taxRegistrationStatus(entity.getTaxRegistrationStatus())
                .customerClassification(entity.getCustomerClassification())
                .exemptionCertificateNumber(entity.getExemptionCertificateNumber())
                .exemptionReason(entity.getExemptionReason())
                .exemptionExpiresAt(entity.getExemptionExpiresAt())
                .verificationNotes(entity.getVerificationNotes())
                .verifiedAt(entity.getVerifiedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String maskTaxId(String taxId) {
        if (taxId == null || taxId.isBlank()) return null;
        String trimmed = taxId.trim();
        if (trimmed.length() <= 6) {
            return "******";
        }
        return trimmed.substring(0, 4) + "****" + trimmed.substring(trimmed.length() - 3);
    }
}
