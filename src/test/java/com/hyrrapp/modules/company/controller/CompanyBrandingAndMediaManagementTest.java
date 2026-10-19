package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMedia;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMediaRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyBrandingService;
import com.hyrrapp.modules.company.service.CompanyBrandingStorageService;
import com.hyrrapp.modules.company.service.CompanyProfileService;
import com.hyrrapp.modules.company.service.impl.CompanyBrandingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CompanyBrandingAndMediaManagementTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyMediaRepository companyMediaRepository;

    @Mock
    private CompanyBrandingStorageService storageService;

    @Mock
    private CompanyProfileService companyProfileService;

    private CompanyBrandingService brandingService;
    private CompanyBrandingController brandingController;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private User ownerUser;
    private User recruiterUser;
    private User otherCompanyUser;
    private UserPrincipal ownerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal otherCompanyPrincipal;

    private Company company1;
    private Company company2;
    private CompanyMember ownerMember;
    private CompanyMember recruiterMember;

    // 1x1 valid PNG image bytes
    private static final byte[] VALID_PNG_BYTES = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89
    };

    // Valid JPEG header
    private static final byte[] VALID_JPEG_BYTES = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    };

    private UserPrincipal activePrincipal;

    @BeforeEach
    void setUp() {
        brandingService = new CompanyBrandingServiceImpl(
                companyRepository,
                companyMemberRepository,
                companyMediaRepository,
                storageService,
                companyProfileService
        );

        brandingController = new CompanyBrandingController(brandingService);
        objectMapper = new ObjectMapper();

        ownerUser = User.builder().id(100L).email("owner@acme.com").name("Acme Owner").role(Role.USER).build();
        recruiterUser = User.builder().id(101L).email("recruiter@acme.com").name("Acme Recruiter").role(Role.USER).build();
        otherCompanyUser = User.builder().id(200L).email("owner@globex.com").name("Globex Owner").role(Role.USER).build();

        ownerPrincipal = UserPrincipal.create(ownerUser);
        recruiterPrincipal = UserPrincipal.create(recruiterUser);
        otherCompanyPrincipal = UserPrincipal.create(otherCompanyUser);

        activePrincipal = ownerPrincipal;

        company1 = Company.builder()
                .id(1L)
                .name("Acme Corporation")
                .domain("acme.com")
                .primaryBrandColor("#2563EB")
                .secondaryBrandColor("#0F172A")
                .status("ACTIVE")
                .deleted(false)
                .build();

        company2 = Company.builder()
                .id(2L)
                .name("Globex Corporation")
                .domain("globex.com")
                .status("ACTIVE")
                .deleted(false)
                .build();

        ownerMember = CompanyMember.builder()
                .id(10L)
                .user(ownerUser)
                .company(company1)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        recruiterMember = CompanyMember.builder()
                .id(11L)
                .user(recruiterUser)
                .company(company1)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return activePrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(brandingController)
                .setCustomArgumentResolvers(authPrincipalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("Upload logo succeeds for authorized company owner and updates company logoUrl")
    void testUploadLogoSuccess() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(storageService.storeAsset(eq(1L), eq("logo"), anyString(), any()))
                .thenReturn("companies/1/logo/2026/10/uuid_logo.png");
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", VALID_PNG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/branding/logo").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assetType").value("LOGO"))
                .andExpect(jsonPath("$.data.url").value("/api/companies/public/assets/companies/1/logo/2026/10/uuid_logo.png"));

        assertEquals("/api/companies/public/assets/companies/1/logo/2026/10/uuid_logo.png", company1.getLogoUrl());
        verify(storageService, times(1)).storeAsset(eq(1L), eq("logo"), eq("logo.png"), any());
    }

    @Test
    @DisplayName("Upload logo replaces existing asset and deletes previous storage reference")
    void testUploadLogoReplacesOldAsset() throws Exception {
        company1.setLogoUrl("/api/companies/public/assets/companies/1/logo/2026/10/old_logo.png");

        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(storageService.storeAsset(eq(1L), eq("logo"), anyString(), any()))
                .thenReturn("companies/1/logo/2026/10/new_logo.png");
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MockMultipartFile file = new MockMultipartFile(
                "file", "new_logo.png", "image/png", VALID_PNG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/branding/logo").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals("/api/companies/public/assets/companies/1/logo/2026/10/new_logo.png", company1.getLogoUrl());
        verify(storageService).deleteAsset("companies/1/logo/2026/10/old_logo.png");
    }

    @Test
    @DisplayName("Delete logo clears logoUrl and removes asset from storage")
    void testDeleteLogoSuccess() throws Exception {
        company1.setLogoUrl("/api/companies/public/assets/companies/1/logo/2026/10/logo.png");

        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(delete("/api/company/1/branding/logo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertNull(company1.getLogoUrl());
        verify(storageService).deleteAsset("companies/1/logo/2026/10/logo.png");
    }

    @Test
    @DisplayName("Upload banner succeeds and updates company bannerUrl")
    void testUploadBannerSuccess() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(storageService.storeAsset(eq(1L), eq("banner"), anyString(), any()))
                .thenReturn("companies/1/banner/2026/10/uuid_banner.jpg");
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MockMultipartFile file = new MockMultipartFile(
                "file", "banner.jpg", "image/jpeg", VALID_JPEG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/branding/banner").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assetType").value("BANNER"))
                .andExpect(jsonPath("$.data.url").value("/api/companies/public/assets/companies/1/banner/2026/10/uuid_banner.jpg"));

        assertEquals("/api/companies/public/assets/companies/1/banner/2026/10/uuid_banner.jpg", company1.getBannerUrl());
    }

    @Test
    @DisplayName("Update branding palette and social links persists successfully")
    void testUpdateBrandingAndSocialLinks() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CompanyProfileResponse mockProfile = CompanyProfileResponse.builder()
                .companyId(1L)
                .name("Acme Corporation")
                .tagline("Leading the Future")
                .primaryBrandColor("#3B82F6")
                .secondaryBrandColor("#1E293B")
                .linkedinUrl("https://www.linkedin.com/company/acme")
                .twitterUrl("https://x.com/acme")
                .githubUrl("https://github.com/acme")
                .facebookUrl("https://facebook.com/acme")
                .websiteUrl("https://acme.com")
                .build();
        when(companyProfileService.getCompanyProfile(eq(1L), any())).thenReturn(mockProfile);

        UpdateCompanyBrandingRequest request = UpdateCompanyBrandingRequest.builder()
                .tagline("Leading the Future")
                .primaryBrandColor("#3B82F6")
                .secondaryBrandColor("#1E293B")
                .linkedinUrl("https://www.linkedin.com/company/acme")
                .twitterUrl("https://x.com/acme")
                .githubUrl("https://github.com/acme")
                .facebookUrl("https://facebook.com/acme")
                .websiteUrl("https://acme.com")
                .build();

        mockMvc.perform(put("/api/company/1/branding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tagline").value("Leading the Future"))
                .andExpect(jsonPath("$.data.primaryBrandColor").value("#3B82F6"))
                .andExpect(jsonPath("$.data.linkedinUrl").value("https://www.linkedin.com/company/acme"));

        assertEquals("#3B82F6", company1.getPrimaryBrandColor());
        assertEquals("#1E293B", company1.getSecondaryBrandColor());
        assertEquals("Leading the Future", company1.getTagline());
        assertEquals("https://www.linkedin.com/company/acme", company1.getSocialLinkedin());
        assertEquals("https://x.com/acme", company1.getSocialTwitter());
        assertEquals("https://github.com/acme", company1.getSocialGithub());
        assertEquals("https://facebook.com/acme", company1.getSocialFacebook());
        assertEquals("https://acme.com", company1.getWebsite());
    }

    @Test
    @DisplayName("Branding update rejects invalid hex color values")
    void testUpdateBrandingRejectsInvalidHexColor() throws Exception {
        UpdateCompanyBrandingRequest request = UpdateCompanyBrandingRequest.builder()
                .primaryBrandColor("blue")
                .build();

        mockMvc.perform(put("/api/company/1/branding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Branding update rejects unsafe javascript URL schemes")
    void testUpdateBrandingRejectsUnsafeUrls() throws Exception {
        UpdateCompanyBrandingRequest request = UpdateCompanyBrandingRequest.builder()
                .linkedinUrl("javascript:alert(1)")
                .build();

        mockMvc.perform(put("/api/company/1/branding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Upload company media adds photo to gallery and returns media item")
    void testUploadCompanyMedia() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company1));
        when(storageService.storeAsset(eq(1L), eq("gallery"), anyString(), any()))
                .thenReturn("companies/1/gallery/2026/10/uuid_hq.jpg");
        when(companyMediaRepository.countByCompanyId(1L)).thenReturn(0L);

        CompanyMedia savedMedia = CompanyMedia.builder()
                .id(50L)
                .companyId(1L)
                .title("HQ Office Space")
                .caption("Main open floor")
                .mediaType("IMAGE")
                .storageReference("companies/1/gallery/2026/10/uuid_hq.jpg")
                .url("/api/companies/public/assets/companies/1/gallery/2026/10/uuid_hq.jpg")
                .mimeType("image/jpeg")
                .fileSize(1024L)
                .displayOrder(0)
                .isPublished(true)
                .build();
        when(companyMediaRepository.save(any(CompanyMedia.class))).thenReturn(savedMedia);

        MockMultipartFile file = new MockMultipartFile(
                "file", "hq.jpg", "image/jpeg", VALID_JPEG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/media")
                        .file(file)
                        .param("title", "HQ Office Space")
                        .param("caption", "Main open floor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(50L))
                .andExpect(jsonPath("$.data.title").value("HQ Office Space"))
                .andExpect(jsonPath("$.data.url").value("/api/companies/public/assets/companies/1/gallery/2026/10/uuid_hq.jpg"));

        verify(companyMediaRepository).save(any(CompanyMedia.class));
    }

    @Test
    @DisplayName("Delete company media removes entity and deletes stored file")
    void testDeleteCompanyMedia() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(ownerUser.getId(), 1L))
                .thenReturn(Optional.of(ownerMember));

        CompanyMedia media = CompanyMedia.builder()
                .id(50L)
                .companyId(1L)
                .title("Old Photo")
                .storageReference("companies/1/gallery/2026/10/old.jpg")
                .build();
        when(companyMediaRepository.findByIdAndCompanyId(50L, 1L)).thenReturn(Optional.of(media));

        mockMvc.perform(delete("/api/company/1/media/50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(companyMediaRepository).delete(media);
        verify(storageService).deleteAsset("companies/1/gallery/2026/10/old.jpg");
    }

    @Test
    @DisplayName("Tenant isolation rejects user from Company B attempting to modify Company A branding")
    void testTenantIsolationRejection() throws Exception {
        activePrincipal = otherCompanyPrincipal; // user 200

        when(companyMemberRepository.findByUserIdAndCompanyId(200L, 1L))
                .thenReturn(Optional.empty());

        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", VALID_PNG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/branding/logo").file(file))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Non-admin role (Recruiter) cannot upload company logo")
    void testRoleAuthorizationRejectionForRecruiter() throws Exception {
        activePrincipal = recruiterPrincipal; // user 101

        when(companyMemberRepository.findByUserIdAndCompanyId(101L, 1L))
                .thenReturn(Optional.of(recruiterMember));

        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", VALID_PNG_BYTES
        );

        mockMvc.perform(multipart("/api/company/1/branding/logo").file(file))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Public asset streaming returns binary image with correct headers and cache control")
    void testPublicAssetStreaming() throws Exception {
        when(storageService.retrieveAsset("companies/1/logo/2026/10/logo.png"))
                .thenReturn(VALID_PNG_BYTES);

        mockMvc.perform(get("/api/companies/public/assets/companies/1/logo/2026/10/logo.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Cache-Control"))
                .andExpect(content().bytes(VALID_PNG_BYTES));
    }
}
