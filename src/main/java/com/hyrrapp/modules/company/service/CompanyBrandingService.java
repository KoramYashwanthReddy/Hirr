package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CompanyBrandingService {

    BrandingAssetUploadResponse uploadLogo(Long companyId, MultipartFile file, UserPrincipal principal);

    void deleteLogo(Long companyId, UserPrincipal principal);

    BrandingAssetUploadResponse uploadBanner(Long companyId, MultipartFile file, UserPrincipal principal);

    void deleteBanner(Long companyId, UserPrincipal principal);

    CompanyProfileResponse updateBranding(Long companyId, UpdateCompanyBrandingRequest request, UserPrincipal principal);

    List<CompanyMediaResponse> getCompanyMedia(Long companyId, UserPrincipal principal);

    List<CompanyMediaResponse> getPublicCompanyMedia(Long companyId);

    CompanyMediaResponse uploadMedia(Long companyId, MultipartFile file, String title, String caption, UserPrincipal principal);

    void deleteMedia(Long companyId, Long mediaId, UserPrincipal principal);

    byte[] retrieveAsset(String storageReference);
}
