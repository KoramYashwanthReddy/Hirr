package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.dto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.Year;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class CompanyVerificationValidator {

    // Regulatory & tax patterns
    private static final Pattern GSTIN_PATTERN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");
    private static final Pattern US_EIN_PATTERN = Pattern.compile("^\\d{2}-\\d{7}$");
    private static final Pattern INDIA_CIN_PATTERN = Pattern.compile("^[UL]\\d{5}[A-Z]{2}\\d{4}[A-Z]{3}\\d{6}$");
    private static final Pattern INDIA_LLPIN_PATTERN = Pattern.compile("^[A-Z]{3}-\\d{4}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final TaxIdentificationValidator taxIdentificationValidator;
    private final AuthorizedRepresentativeValidator authorizedRepresentativeValidator;
    private final BusinessAddressValidator businessAddressValidator;

    public CompanyVerificationValidator() {
        this.taxIdentificationValidator = new TaxIdentificationValidator();
        this.authorizedRepresentativeValidator = new AuthorizedRepresentativeValidator();
        this.businessAddressValidator = new BusinessAddressValidator();
    }

    public CompanyVerificationValidator(TaxIdentificationValidator taxIdentificationValidator) {
        this.taxIdentificationValidator = taxIdentificationValidator != null
                ? taxIdentificationValidator
                : new TaxIdentificationValidator();
        this.authorizedRepresentativeValidator = new AuthorizedRepresentativeValidator();
        this.businessAddressValidator = new BusinessAddressValidator();
    }

    public CompanyVerificationValidator(TaxIdentificationValidator taxIdentificationValidator,
                                        AuthorizedRepresentativeValidator authorizedRepresentativeValidator) {
        this.taxIdentificationValidator = taxIdentificationValidator != null
                ? taxIdentificationValidator
                : new TaxIdentificationValidator();
        this.authorizedRepresentativeValidator = authorizedRepresentativeValidator != null
                ? authorizedRepresentativeValidator
                : new AuthorizedRepresentativeValidator();
        this.businessAddressValidator = new BusinessAddressValidator();
    }

    @Autowired
    public CompanyVerificationValidator(TaxIdentificationValidator taxIdentificationValidator,
                                        AuthorizedRepresentativeValidator authorizedRepresentativeValidator,
                                        BusinessAddressValidator businessAddressValidator) {
        this.taxIdentificationValidator = taxIdentificationValidator != null
                ? taxIdentificationValidator
                : new TaxIdentificationValidator();
        this.authorizedRepresentativeValidator = authorizedRepresentativeValidator != null
                ? authorizedRepresentativeValidator
                : new AuthorizedRepresentativeValidator();
        this.businessAddressValidator = businessAddressValidator != null
                ? businessAddressValidator
                : new BusinessAddressValidator();
    }

    // Permitted file types
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".pdf",
            ".png",
            ".jpg",
            ".jpeg"
    );

    /**
     * Validates and normalizes company information for verification
     */
    public void validateCompanyInformation(CompanyInformationUpdateRequest request) {
        if (request == null) {
            throw new BadRequestException("Company information request payload cannot be null");
        }

        // Normalize text fields
        if (request.getLegalName() != null) {
            request.setLegalName(request.getLegalName().trim());
        }
        if (request.getDisplayName() != null) {
            request.setDisplayName(request.getDisplayName().trim());
        }
        if (request.getBusinessRegistrationNumber() != null) {
            request.setBusinessRegistrationNumber(request.getBusinessRegistrationNumber().trim().toUpperCase());
        }
        if (request.getTaxId() != null) {
            request.setTaxId(request.getTaxId().trim().toUpperCase());
        }
        if (request.getCountry() != null) {
            request.setCountry(request.getCountry().trim());
        }
        request.setCompanyType(trimToNull(request.getCompanyType()));
        request.setIndustry(trimToNull(request.getIndustry()));
        request.setCompanySize(trimToNull(request.getCompanySize()));
        request.setStateOrRegion(trimToNull(request.getStateOrRegion()));
        request.setCity(trimToNull(request.getCity()));
        request.setPostalCode(trimToNull(request.getPostalCode()));
        request.setBusinessAddress(trimToNull(request.getBusinessAddress()));
        request.setContactEmail(trimToNull(request.getContactEmail()));
        request.setContactPhone(trimToNull(request.getContactPhone()));
        request.setWebsiteUrl(trimToNull(request.getWebsiteUrl()));
        request.setDescription(trimToNull(request.getDescription()));
        if (request.getContactEmail() != null) request.setContactEmail(request.getContactEmail().toLowerCase(Locale.ROOT));
        if (request.getFoundedYear() != null && request.getFoundedYear() > Year.now().getValue()) {
            throw new BadRequestException("Established year cannot be in the future");
        }

        String country = request.getCountry() != null ? request.getCountry().toUpperCase() : "";

        // Country-specific registration number validation
        validateRegistrationNumber(country, request.getBusinessRegistrationNumber());

        // Country-specific Tax ID / GSTIN validation if supplied
        if (StringUtils.hasText(request.getTaxId())) {
            validateTaxId(country, request.getTaxId());
        }

        // Validate website URL safely
        if (StringUtils.hasText(request.getWebsiteUrl())) {
            validateWebsiteUrl(request.getWebsiteUrl());
        }

        // Validate contact email
        if (StringUtils.hasText(request.getContactEmail())) {
            if (!EMAIL_PATTERN.matcher(request.getContactEmail().trim()).matches()) {
                throw new BadRequestException("Contact email has an invalid format: " + request.getContactEmail());
            }
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /**
     * Validates business registration number format depending on jurisdiction
     */
    public void validateRegistrationNumber(String country, String regNumber) {
        if (!StringUtils.hasText(regNumber)) {
            throw new BadRequestException("Business registration number is required");
        }

        String cleaned = regNumber.trim().toUpperCase();
        if (cleaned.length() < 2 || cleaned.length() > 100) {
            throw new BadRequestException("Business registration number must be between 2 and 100 characters");
        }

        if ("INDIA".equalsIgnoreCase(country) || "IN".equalsIgnoreCase(country)) {
            // Can be CIN, LLPIN, or standard alphanumeric registration ID (min 5 chars)
            boolean isCin = INDIA_CIN_PATTERN.matcher(cleaned).matches();
            boolean isLlpin = INDIA_LLPIN_PATTERN.matcher(cleaned).matches();
            boolean isGeneralAlnum = cleaned.matches("^[A-Z0-9-]{5,30}$");
            if (!isCin && !isLlpin && !isGeneralAlnum) {
                throw new BadRequestException("Invalid Indian company registration number (CIN, LLPIN, or state registration required): " + regNumber);
            }
        } else if ("USA".equalsIgnoreCase(country) || "UNITED STATES".equalsIgnoreCase(country) || "US".equalsIgnoreCase(country)) {
            boolean isEin = US_EIN_PATTERN.matcher(cleaned).matches();
            boolean isStateReg = cleaned.matches("^[A-Z0-9-]{4,25}$");
            if (!isEin && !isStateReg) {
                throw new BadRequestException("Invalid US business registration number or EIN format: " + regNumber);
            }
        } else {
            // General international registration format (alphanumeric, dashes, slashes)
            if (!cleaned.matches("^[A-Za-z0-9/-]{2,50}$")) {
                throw new BadRequestException("Business registration number contains invalid characters: " + regNumber);
            }
        }
    }

    /**
     * Validates Tax ID (e.g. GSTIN/PAN for India, EIN for US, or general international tax ID)
     */
    public void validateTaxId(String country, String taxId) {
        if (!StringUtils.hasText(taxId)) {
            return;
        }
        String cleaned = taxId.trim().toUpperCase();
        if ("INDIA".equalsIgnoreCase(country) || "IN".equalsIgnoreCase(country)) {
            if (cleaned.length() == 10) {
                taxIdentificationValidator.validatePan(cleaned);
            } else if (cleaned.length() == 15) {
                if (!GSTIN_PATTERN.matcher(cleaned).matches()) {
                    throw new BadRequestException("Invalid GSTIN format for India. Expected format: 22AAAAA0000A1Z5");
                }
            } else {
                throw new BadRequestException("Invalid Indian tax identifier. Expected 10-character PAN or 15-character GSTIN.");
            }
        } else if ("USA".equalsIgnoreCase(country) || "UNITED STATES".equalsIgnoreCase(country) || "US".equalsIgnoreCase(country)) {
            if (!US_EIN_PATTERN.matcher(cleaned).matches()) {
                throw new BadRequestException("Invalid US Federal EIN format. Expected format: XX-XXXXXXX");
            }
        } else {
            taxIdentificationValidator.validateTaxIdByJurisdiction(country, cleaned);
        }
    }

    /**
     * Validates website URL safely
     */
    public void validateWebsiteUrl(String url) {
        try {
            URI uri = URI.create(url.trim());
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new BadRequestException("Website URL must specify http or https protocol: " + url);
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BadRequestException("Website URL must contain a valid domain host: " + url);
            }
            // Disallow local loopback or private ranges in production URLs
            String host = uri.getHost().toLowerCase();
            if (host.equals("localhost") || host.equals("127.0.0.1") || host.endsWith(".local")) {
                throw new BadRequestException("Company website URL cannot point to localhost or internal addresses");
            }
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Malformed website URL format: " + url);
        }
    }

    /**
     * Validates stage submission payload against configured requirements
     */
    public void validateStageSubmission(
            String stageKey,
            StageSubmissionRequest request,
            List<String> requiredFields,
            List<String> requiredEvidenceTypes,
            int uploadedEvidenceCount) {

        if (request == null) {
            throw new BadRequestException("Stage submission payload cannot be null");
        }

        if (!request.isDeclarationAccepted()) {
            throw new BadRequestException("Declaration of truthfulness must be accepted before submitting stage: " + stageKey);
        }

        // Validate required fields presence in stageData
        if (requiredFields != null && !requiredFields.isEmpty()) {
            Map<String, Object> data = request.getStageData();
            if (data == null) {
                data = Collections.emptyMap();
            }

            List<String> missingFields = new ArrayList<>();
            for (String field : requiredFields) {
                if ("TAX_IDENTIFICATION".equalsIgnoreCase(stageKey) && "gstin".equalsIgnoreCase(field)) {
                    // GSTIN is conditional in TAX_IDENTIFICATION stage:
                    // not missing if taxId is provided and entity is exempt or not GST registered
                    continue;
                }
                Object val = data.get(field);
                if (val == null || (val instanceof String s && s.trim().isEmpty())) {
                    missingFields.add(field);
                }
            }

            if (!missingFields.isEmpty()) {
                throw new BadRequestException(
                        "Cannot submit stage '" + stageKey + "'. Missing required fields: " + String.join(", ", missingFields)
                );
            }
        }

        // Semantic validation for TAX_IDENTIFICATION stage
        if ("TAX_IDENTIFICATION".equalsIgnoreCase(stageKey)) {
            validateTaxIdentificationStageData(request.getStageData());
        }

        // Semantic validation for AUTHORIZED_REPRESENTATIVE stage
        if ("AUTHORIZED_REPRESENTATIVE".equalsIgnoreCase(stageKey)) {
            validateAuthorizedRepresentativeStageData(request.getStageData());
        }

        // Semantic validation for BUSINESS_ADDRESS stage
        if ("BUSINESS_ADDRESS".equalsIgnoreCase(stageKey)) {
            validateBusinessAddressStageData(request.getStageData());
        }

        // Validate evidence requirements
        if (requiredEvidenceTypes != null && !requiredEvidenceTypes.isEmpty()) {
            int providedEvidence = (request.getEvidenceDocumentIds() != null ? request.getEvidenceDocumentIds().size() : 0) + uploadedEvidenceCount;
            boolean isAlternativeEvidenceStage = "BUSINESS_REGISTRATION".equalsIgnoreCase(stageKey)
                    || "TAX_IDENTIFICATION".equalsIgnoreCase(stageKey)
                    || "AUTHORIZED_REPRESENTATIVE".equalsIgnoreCase(stageKey)
                    || "BUSINESS_ADDRESS".equalsIgnoreCase(stageKey);
            int minRequired = isAlternativeEvidenceStage ? 1 : requiredEvidenceTypes.size();
            if (providedEvidence < minRequired) {
                throw new BadRequestException(
                        "Cannot submit stage '" + stageKey + "'. Required evidence documents are incomplete. Required: " +
                                String.join(", ", requiredEvidenceTypes)
                );
            }
        }
    }

    /**
     * Validates data submitted for TAX_IDENTIFICATION stage
     */
    public void validateTaxIdentificationStageData(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            throw new BadRequestException("Tax identification details are required before submitting stage: TAX_IDENTIFICATION");
        }

        String taxId = data.get("taxId") != null ? String.valueOf(data.get("taxId")).trim() : null;
        String gstin = data.get("gstin") != null ? String.valueOf(data.get("gstin")).trim() : null;
        String country = data.get("country") != null ? String.valueOf(data.get("country")).trim() : "India";

        if (!StringUtils.hasText(taxId) && !StringUtils.hasText(gstin)) {
            throw new BadRequestException("Cannot submit stage 'TAX_IDENTIFICATION'. At least one valid tax identifier (Tax ID/PAN or GSTIN) must be provided.");
        }

        if (StringUtils.hasText(taxId)) {
            taxIdentificationValidator.validateTaxIdByJurisdiction(country, taxId);
        }

        if (StringUtils.hasText(gstin)) {
            boolean validChecksum = taxIdentificationValidator.isValidGstinChecksum(gstin);
            taxIdentificationValidator.validateGstin(gstin, validChecksum);
            if (StringUtils.hasText(taxId) && taxId.length() == 10) {
                taxIdentificationValidator.validatePanAndGstinMatch(taxId, gstin);
            }
        }
    }

    public TaxIdentificationValidator getTaxIdentificationValidator() {
        return taxIdentificationValidator;
    }

    /**
     * Validates data submitted for AUTHORIZED_REPRESENTATIVE stage
     */
    public void validateAuthorizedRepresentativeStageData(Map<String, Object> data) {
        authorizedRepresentativeValidator.validateRepresentative(data);
    }

    public AuthorizedRepresentativeValidator getAuthorizedRepresentativeValidator() {
        return authorizedRepresentativeValidator;
    }

    /**
     * Validates data submitted for BUSINESS_ADDRESS stage
     */
    public void validateBusinessAddressStageData(Map<String, Object> data) {
        businessAddressValidator.validateBusinessAddress(data);
    }

    public BusinessAddressValidator getBusinessAddressValidator() {
        return businessAddressValidator;
    }

    /**
     * Validates reviewer decisions against allowed actions and required reasons
     */
    public void validateReviewerDecision(StageDecisionRequest request, String currentStageStatus) {
        if (request == null) {
            throw new BadRequestException("Stage decision payload cannot be null");
        }

        String decision = request.getDecision();
        if (!StringUtils.hasText(decision)) {
            throw new BadRequestException("Reviewer decision action is required");
        }

        decision = decision.trim().toUpperCase();
        boolean isApproval = decision.equals("APPROVE_STAGE") || decision.equals("APPROVE") || decision.equals("COMPLETED");
        boolean isCorrection = decision.equals("REQUEST_CORRECTIONS") || decision.equals("REQUEST_CHANGES") || decision.equals("ACTION_REQUIRED");
        boolean isRejection = decision.equals("REJECT_STAGE") || decision.equals("REJECT");

        if (!isApproval && !isCorrection && !isRejection) {
            throw new BadRequestException("Invalid reviewer decision: " + decision +
                    ". Allowed actions: APPROVE_STAGE, REQUEST_CORRECTIONS, REJECT_STAGE");
        }

        if (isRejection && !StringUtils.hasText(request.getReviewerReason())) {
            throw new BadRequestException("A valid explanation/reason is strictly required when rejecting a verification stage");
        }

        if (isCorrection) {
            boolean hasExplanation = StringUtils.hasText(request.getCorrectionExplanation()) || StringUtils.hasText(request.getReviewerReason());
            boolean hasRequestedFields = request.getRequestedFields() != null && !request.getRequestedFields().isEmpty();
            if (!hasExplanation && !hasRequestedFields) {
                throw new BadRequestException("A correction explanation or list of requested fields is required when requesting corrections");
            }
        }
    }

    /**
     * Validates clarification request payload
     */
    public void validateClarificationRequest(ClarificationRequest request) {
        if (request == null) {
            throw new BadRequestException("Clarification request payload cannot be null");
        }
        if (!StringUtils.hasText(request.getStageKey())) {
            throw new BadRequestException("Stage key is required for clarification request");
        }
        if (!StringUtils.hasText(request.getMessage()) || request.getMessage().trim().length() < 10) {
            throw new BadRequestException("Clarification message must be at least 10 characters long");
        }
        if (request.getMessage().trim().length() > 2000) {
            throw new BadRequestException("Clarification message must not exceed 2000 characters");
        }
        if (!StringUtils.hasText(request.getCategory())) {
            throw new BadRequestException("Clarification category is required");
        }
    }

    /**
     * Validates pagination and sorting query parameters safely
     */
    public void validatePaginationAndSorting(int page, int size, String sortBy, String sortDir, Set<String> allowedSortFields) {
        if (page < 0) {
            throw new BadRequestException("Page number cannot be negative (provided: " + page + ")");
        }
        if (size < 1 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100 (provided: " + size + ")");
        }
        if (StringUtils.hasText(sortBy) && allowedSortFields != null && !allowedSortFields.isEmpty()) {
            if (!allowedSortFields.contains(sortBy)) {
                throw new BadRequestException("Invalid sort field: '" + sortBy + "'. Allowed sort fields: " + String.join(", ", allowedSortFields));
            }
        }
        if (StringUtils.hasText(sortDir)) {
            String dir = sortDir.trim().toUpperCase();
            if (!dir.equals("ASC") && !dir.equals("DESC")) {
                throw new BadRequestException("Sort direction must be either ASC or DESC (provided: " + sortDir + ")");
            }
        }
    }

    /**
     * Validates document metadata before file upload/persistence
     */
    public void validateDocumentMetadata(String originalFilename, String contentType, long fileSize, long maxSizeBytes) {
        if (!StringUtils.hasText(originalFilename)) {
            throw new BadRequestException("Original document filename is required");
        }

        // Sanitize and detect path traversal
        if (originalFilename.contains("..") || originalFilename.contains("/") || originalFilename.contains("\\")) {
            throw new BadRequestException("Invalid document filename containing path traversal characters: " + originalFilename);
        }

        // Validate extension
        String lowerName = originalFilename.toLowerCase();
        boolean hasAllowedExtension = ALLOWED_EXTENSIONS.stream().anyMatch(lowerName::endsWith);
        if (!hasAllowedExtension) {
            throw new BadRequestException("Unsupported document file extension. Allowed extensions: .pdf, .png, .jpg, .jpeg");
        }

        // Validate MIME type
        if (!StringUtils.hasText(contentType) || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Unsupported media type: " + contentType + ". Allowed types: application/pdf, image/png, image/jpeg");
        }

        // Validate file size
        if (fileSize <= 0) {
            throw new BadRequestException("Uploaded document cannot be empty (0 bytes)");
        }
        if (fileSize > maxSizeBytes) {
            throw new BadRequestException("Uploaded document exceeds maximum allowed size of " + (maxSizeBytes / (1024 * 1024)) + " MB");
        }
    }
}
