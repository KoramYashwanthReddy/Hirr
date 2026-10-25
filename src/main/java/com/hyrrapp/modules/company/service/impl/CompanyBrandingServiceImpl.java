package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMedia;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMediaRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyBrandingService;
import com.hyrrapp.modules.company.service.CompanyBrandingStorageService;
import com.hyrrapp.modules.company.service.CompanyProfileService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompanyBrandingServiceImpl implements CompanyBrandingService {

    private static final long MAX_LOGO_SIZE = 5 * 1024 * 1024;    // 5 MB
    private static final long MAX_BANNER_SIZE = 10 * 1024 * 1024; // 10 MB
    private static final long MAX_MEDIA_SIZE = 8 * 1024 * 1024;   // 8 MB

    private static final Pattern SAFE_URL_PATTERN = Pattern.compile("^https?://[\\w.-]+(:\\d+)?(/.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$");
    private static final String PUBLIC_ASSET_PREFIX = "/api/companies/public/assets/";

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMediaRepository companyMediaRepository;
    private final CompanyBrandingStorageService storageService;
    private final CompanyProfileService companyProfileService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService matrixService;

    @Override
    @Transactional
    public BrandingAssetUploadResponse uploadLogo(Long companyId, MultipartFile file, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        validateUploadFile(file, MAX_LOGO_SIZE, "Logo");

        Company company = findCompanyOrThrow(companyId);

        try {
            byte[] bytes = file.getBytes();
            String oldLogoUrl = company.getLogoUrl();

            String storageRef = storageService.storeAsset(companyId, "logo", file.getOriginalFilename(), bytes);
            String assetUrl = PUBLIC_ASSET_PREFIX + storageRef;

            company.setLogoUrl(assetUrl);
            companyRepository.save(company);

            // Clean up old asset if it was stored internally
            cleanUpOldAssetIfInternal(oldLogoUrl);

            log.info("Successfully updated logo for company {} by user {}", companyId, principal.getUsername());
            return BrandingAssetUploadResponse.builder()
                    .assetType("LOGO")
                    .url(assetUrl)
                    .storageReference(storageRef)
                    .originalFilename(file.getOriginalFilename())
                    .mimeType(file.getContentType())
                    .fileSize(file.getSize())
                    .uploadedAt(LocalDateTime.now())
                    .build();
        } catch (IOException e) {
            log.error("Failed to read logo upload bytes for company {}", companyId, e);
            throw new RuntimeException("Could not read logo upload content: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void deleteLogo(Long companyId, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        Company company = findCompanyOrThrow(companyId);

        String oldLogoUrl = company.getLogoUrl();
        company.setLogoUrl(null);
        companyRepository.save(company);

        cleanUpOldAssetIfInternal(oldLogoUrl);
        log.info("Removed logo for company {} by user {}", companyId, principal.getUsername());
    }

    @Override
    @Transactional
    public BrandingAssetUploadResponse uploadBanner(Long companyId, MultipartFile file, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        validateUploadFile(file, MAX_BANNER_SIZE, "Cover Banner");

        Company company = findCompanyOrThrow(companyId);

        try {
            byte[] bytes = file.getBytes();
            String oldBannerUrl = company.getBannerUrl();

            String storageRef = storageService.storeAsset(companyId, "banner", file.getOriginalFilename(), bytes);
            String assetUrl = PUBLIC_ASSET_PREFIX + storageRef;

            company.setBannerUrl(assetUrl);
            companyRepository.save(company);

            cleanUpOldAssetIfInternal(oldBannerUrl);

            log.info("Successfully updated cover banner for company {} by user {}", companyId, principal.getUsername());
            return BrandingAssetUploadResponse.builder()
                    .assetType("BANNER")
                    .url(assetUrl)
                    .storageReference(storageRef)
                    .originalFilename(file.getOriginalFilename())
                    .mimeType(file.getContentType())
                    .fileSize(file.getSize())
                    .uploadedAt(LocalDateTime.now())
                    .build();
        } catch (IOException e) {
            log.error("Failed to read banner upload bytes for company {}", companyId, e);
            throw new RuntimeException("Could not read banner upload content: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void deleteBanner(Long companyId, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        Company company = findCompanyOrThrow(companyId);

        String oldBannerUrl = company.getBannerUrl();
        company.setBannerUrl(null);
        companyRepository.save(company);

        cleanUpOldAssetIfInternal(oldBannerUrl);
        log.info("Removed cover banner for company {} by user {}", companyId, principal.getUsername());
    }

    @Override
    @Transactional
    public CompanyProfileResponse updateBranding(Long companyId, UpdateCompanyBrandingRequest req, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        Company company = findCompanyOrThrow(companyId);

        if (req.getTagline() != null) {
            company.setTagline(req.getTagline().trim());
        }

        if (req.getPrimaryBrandColor() != null && !req.getPrimaryBrandColor().isBlank()) {
            validateHexColor(req.getPrimaryBrandColor(), "Primary brand color");
            company.setPrimaryBrandColor(req.getPrimaryBrandColor().trim());
        }

        if (req.getSecondaryBrandColor() != null && !req.getSecondaryBrandColor().isBlank()) {
            validateHexColor(req.getSecondaryBrandColor(), "Secondary brand color");
            company.setSecondaryBrandColor(req.getSecondaryBrandColor().trim());
        }

        // Validate and assign social links
        if (req.getLinkedinUrl() != null) {
            validateUrlScheme(req.getLinkedinUrl(), "LinkedIn URL");
            company.setSocialLinkedin(req.getLinkedinUrl().trim());
        }
        if (req.getTwitterUrl() != null) {
            validateUrlScheme(req.getTwitterUrl(), "Twitter URL");
            company.setSocialTwitter(req.getTwitterUrl().trim());
        }
        if (req.getInstagramUrl() != null) {
            validateUrlScheme(req.getInstagramUrl(), "Instagram URL");
            company.setSocialInstagram(req.getInstagramUrl().trim());
        }
        if (req.getYoutubeUrl() != null) {
            validateUrlScheme(req.getYoutubeUrl(), "YouTube URL");
            company.setSocialYoutube(req.getYoutubeUrl().trim());
        }
        if (req.getGithubUrl() != null) {
            validateUrlScheme(req.getGithubUrl(), "GitHub URL");
            company.setSocialGithub(req.getGithubUrl().trim());
        }
        if (req.getFacebookUrl() != null) {
            validateUrlScheme(req.getFacebookUrl(), "Facebook URL");
            company.setSocialFacebook(req.getFacebookUrl().trim());
        }
        if (req.getWebsiteUrl() != null) {
            validateUrlScheme(req.getWebsiteUrl(), "Website URL");
            company.setWebsite(req.getWebsiteUrl().trim());
        }

        if (req.getLogoUrl() != null) {
            company.setLogoUrl(req.getLogoUrl().trim());
        }
        if (req.getBannerUrl() != null) {
            company.setBannerUrl(req.getBannerUrl().trim());
        }

        Company saved = companyRepository.save(company);
        log.info("Updated branding & social links for company {} by user {}", companyId, principal.getUsername());
        return companyProfileService.getCompanyProfile(saved.getId(), principal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyMediaResponse> getCompanyMedia(Long companyId, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        return companyMediaRepository.findByCompanyIdOrderByDisplayOrderAscCreatedAtAsc(companyId)
                .stream()
                .map(this::toMediaResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyMediaResponse> getPublicCompanyMedia(Long companyId) {
        findCompanyOrThrow(companyId);
        return companyMediaRepository.findByCompanyIdAndIsPublishedTrueOrderByDisplayOrderAscCreatedAtAsc(companyId)
                .stream()
                .map(this::toMediaResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanyMediaResponse uploadMedia(Long companyId, MultipartFile file, String title, String caption, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);
        validateUploadFile(file, MAX_MEDIA_SIZE, "Gallery Media");

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Media title is required");
        }

        findCompanyOrThrow(companyId);

        try {
            byte[] bytes = file.getBytes();
            String storageRef = storageService.storeAsset(companyId, "gallery", file.getOriginalFilename(), bytes);
            String assetUrl = PUBLIC_ASSET_PREFIX + storageRef;

            int nextOrder = (int) companyMediaRepository.countByCompanyId(companyId);

            CompanyMedia media = CompanyMedia.builder()
                    .companyId(companyId)
                    .title(title.trim())
                    .caption(caption != null ? caption.trim() : null)
                    .mediaType("IMAGE")
                    .storageReference(storageRef)
                    .url(assetUrl)
                    .mimeType(file.getContentType() != null ? file.getContentType() : "image/jpeg")
                    .fileSize(file.getSize())
                    .displayOrder(nextOrder)
                    .isPublished(true)
                    .build();

            CompanyMedia saved = companyMediaRepository.save(media);
            log.info("Uploaded gallery media {} for company {} by user {}", saved.getId(), companyId, principal.getUsername());
            return toMediaResponse(saved);
        } catch (IOException e) {
            log.error("Failed to upload media for company {}", companyId, e);
            throw new RuntimeException("Could not read media file content: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void deleteMedia(Long companyId, Long mediaId, UserPrincipal principal) {
        verifyCompanyAdminAccess(companyId, principal);

        CompanyMedia media = companyMediaRepository.findByIdAndCompanyId(mediaId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Media not found with id " + mediaId + " for company " + companyId));

        String storageRef = media.getStorageReference();
        companyMediaRepository.delete(media);

        if (storageRef != null && !storageRef.isBlank()) {
            storageService.deleteAsset(storageRef);
        }

        log.info("Deleted gallery media {} for company {} by user {}", mediaId, companyId, principal.getUsername());
    }

    @Override
    public byte[] retrieveAsset(String storageReference) {
        return storageService.retrieveAsset(storageReference);
    }

    private Company findCompanyOrThrow(Long companyId) {
        return companyRepository.findById(companyId)
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));
    }

    private void verifyCompanyAdminAccess(Long companyId, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("User must be authenticated to manage company branding");
        }

        boolean isGlobalAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (isGlobalAdmin) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), companyId)
                .orElseThrow(() -> new AccessDeniedException("You do not have active membership in this company"));

        if (member.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Your company membership is not active");
        }

        com.hyrrapp.modules.company.entity.CompanyRole role = member.getRole();
        if (role != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER
                && role != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Only company owners and administrators can manage company branding");
        }

        // Verify CUSTOM_BRANDING entitlement
        if (matrixService != null && userRepository != null) {
            com.hyrrapp.modules.auth.entity.User caller = userRepository.findById(principal.getId()).orElse(null);
            if (caller != null) {
                com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto evaluation = matrixService.evaluateAccess(
                        caller, "CUSTOM_BRANDING", companyId, null, null
                );
                if (!evaluation.isSubscriptionEntitlementGranted()) {
                    throw new com.hyrrapp.modules.billing.exception.FeatureNotEntitledException(
                            "CUSTOM_BRANDING",
                            null,
                            "Access denied: Custom Employer Branding requires a Pro or Enterprise subscription. Upgrade your plan to unlock."
                    );
                }
            }
        }
    }

    private void validateUploadFile(MultipartFile file, long maxSizeBytes, String assetName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(assetName + " file cannot be empty");
        }

        if (file.getSize() > maxSizeBytes) {
            long maxMb = maxSizeBytes / (1024 * 1024);
            throw new IllegalArgumentException(assetName + " exceeds maximum allowed file size of " + maxMb + " MB");
        }

        String contentType = file.getContentType();
        if (contentType != null) {
            String lower = contentType.toLowerCase();
            if (!lower.equals("image/jpeg") && !lower.equals("image/png") && !lower.equals("image/webp") && !lower.equals("image/gif")) {
                throw new IllegalArgumentException("Unsupported media type: " + contentType + ". Allowed formats: PNG, JPEG, WEBP, GIF");
            }
        }
    }

    private void validateHexColor(String hex, String fieldName) {
        if (hex != null && !HEX_COLOR_PATTERN.matcher(hex.trim()).matches()) {
            throw new IllegalArgumentException(fieldName + " must be a valid hex color code (e.g. #2563EB)");
        }
    }

    private void validateUrlScheme(String url, String fieldName) {
        if (url == null || url.isBlank()) return;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("vbscript:")) {
            throw new IllegalArgumentException(fieldName + " contains an unsafe URL scheme");
        }
        if (!SAFE_URL_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(fieldName + " must start with http:// or https:// and be a valid URL");
        }
    }

    private void cleanUpOldAssetIfInternal(String oldUrl) {
        if (oldUrl != null && oldUrl.startsWith(PUBLIC_ASSET_PREFIX)) {
            String ref = oldUrl.substring(PUBLIC_ASSET_PREFIX.length());
            try {
                storageService.deleteAsset(ref);
            } catch (Exception e) {
                log.warn("Could not delete previous asset at {}: {}", ref, e.getMessage());
            }
        }
    }

    private CompanyMediaResponse toMediaResponse(CompanyMedia m) {
        return CompanyMediaResponse.builder()
                .id(m.getId())
                .companyId(m.getCompanyId())
                .title(m.getTitle())
                .caption(m.getCaption())
                .mediaType(m.getMediaType())
                .storageReference(m.getStorageReference())
                .url(m.getUrl())
                .mimeType(m.getMimeType())
                .fileSize(m.getFileSize())
                .displayOrder(m.getDisplayOrder())
                .isPublished(m.getIsPublished())
                .createdAt(m.getCreatedAt())
                .updatedAt(m.getUpdatedAt())
                .build();
    }
}
