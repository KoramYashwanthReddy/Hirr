package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.service.CompanyBrandingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequiredArgsConstructor
@Slf4j
public class CompanyBrandingController {

    private final CompanyBrandingService brandingService;

    // -------------------------------------------------------------
    // PROTECTED COMPANY BRANDING MUTATION ENDPOINTS
    // -------------------------------------------------------------

    @PostMapping(value = "/api/company/{companyId}/branding/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BrandingAssetUploadResponse>> uploadLogo(
            @PathVariable Long companyId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        BrandingAssetUploadResponse response = brandingService.uploadLogo(companyId, file, principal);
        return ResponseEntity.ok(ApiResponse.success("Company logo uploaded successfully", response));
    }

    @DeleteMapping("/api/company/{companyId}/branding/logo")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteLogo(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        brandingService.deleteLogo(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company logo removed successfully", null));
    }

    @PostMapping(value = "/api/company/{companyId}/branding/banner", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BrandingAssetUploadResponse>> uploadBanner(
            @PathVariable Long companyId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        BrandingAssetUploadResponse response = brandingService.uploadBanner(companyId, file, principal);
        return ResponseEntity.ok(ApiResponse.success("Company cover banner uploaded successfully", response));
    }

    @DeleteMapping("/api/company/{companyId}/branding/banner")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteBanner(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        brandingService.deleteBanner(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company cover banner removed successfully", null));
    }

    @PutMapping("/api/company/{companyId}/branding")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> updateBranding(
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateCompanyBrandingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyProfileResponse response = brandingService.updateBranding(companyId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Company branding & social links updated successfully", response));
    }

    // -------------------------------------------------------------
    // PROTECTED COMPANY MEDIA GALLERY ENDPOINTS
    // -------------------------------------------------------------

    @GetMapping("/api/company/{companyId}/media")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanyMediaResponse>>> getCompanyMedia(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CompanyMediaResponse> media = brandingService.getCompanyMedia(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company media retrieved successfully", media));
    }

    @PostMapping(value = "/api/company/{companyId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyMediaResponse>> uploadMedia(
            @PathVariable Long companyId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam(value = "caption", required = false) String caption,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyMediaResponse response = brandingService.uploadMedia(companyId, file, title, caption, principal);
        return ResponseEntity.ok(ApiResponse.success("Company media uploaded successfully", response));
    }

    @DeleteMapping("/api/company/{companyId}/media/{mediaId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteMedia(
            @PathVariable Long companyId,
            @PathVariable Long mediaId,
            @AuthenticationPrincipal UserPrincipal principal) {
        brandingService.deleteMedia(companyId, mediaId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company media removed successfully", null));
    }

    // -------------------------------------------------------------
    // PUBLIC BRANDING & ASSET STREAMING ENDPOINTS
    // -------------------------------------------------------------

    @GetMapping("/api/companies/public/{companyId}/media")
    public ResponseEntity<ApiResponse<List<CompanyMediaResponse>>> getPublicCompanyMedia(@PathVariable Long companyId) {
        List<CompanyMediaResponse> media = brandingService.getPublicCompanyMedia(companyId);
        return ResponseEntity.ok(ApiResponse.success("Public company media retrieved successfully", media));
    }

    @GetMapping({"/api/companies/public/assets/**", "/api/company/public/assets/**"})
    public ResponseEntity<byte[]> streamPublicAsset(HttpServletRequest request) {
        String path = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);
        String prefix = "/assets/";
        int idx = path.indexOf(prefix);
        if (idx == -1) {
            return ResponseEntity.notFound().build();
        }

        String storageRef = path.substring(idx + prefix.length());
        try {
            byte[] bytes = brandingService.retrieveAsset(storageRef);
            MediaType mediaType = resolveMediaType(storageRef);

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(bytes.length))
                    .header("X-Content-Type-Options", "nosniff")
                    .body(bytes);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            log.error("Failed to stream branding asset: {}", storageRef, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    private MediaType resolveMediaType(String filename) {
        if (filename == null) return MediaType.APPLICATION_OCTET_STREAM;
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (lower.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
