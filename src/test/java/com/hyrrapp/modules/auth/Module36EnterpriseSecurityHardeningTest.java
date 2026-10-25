package com.hyrrapp.modules.auth;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.gateway.SanitizedHeaderHttpServletRequestWrapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.service.CompanyDocumentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 36 — Enterprise Security and Secrets Hardening Verification Suite
 */
@SpringBootTest
@ActiveProfiles("test")
public class Module36EnterpriseSecurityHardeningTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private OutboundNetworkSecurityService outboundNetworkSecurityService;

    @Autowired(required = false)
    private CompanyDocumentService companyDocumentService;

    @Autowired
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @Autowired
    private com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;

    private Long testCompanyId;

    @org.junit.jupiter.api.BeforeEach
    public void setupSecurityContext() {
        String email = "secadmin_" + System.currentTimeMillis() + "@example.com";
        User admin = new User();
        admin.setEmail(email);
        admin.setPassword("hashed");
        admin.setRole(Role.SUPER_ADMIN);
        admin.setEnabled(true);
        admin = userRepository.save(admin);

        Company company = Company.builder()
                .name("Security Test Corp")
                .domain("sectest-" + System.currentTimeMillis() + ".com")
                .status("ACTIVE")
                .deleted(false)
                .build();
        company = companyRepository.save(company);
        this.testCompanyId = company.getId();

        UserPrincipal principal = UserPrincipal.create(admin);
        org.springframework.security.authentication.UsernamePasswordAuthenticationToken auth =
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()
                );
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @org.junit.jupiter.api.AfterEach
    public void cleanupSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    // -------------------------------------------------------------
    // 1. JWT TOKEN VALIDATION & ALGORITHM CONFUSION HARDENING
    // -------------------------------------------------------------

    @Test
    @DisplayName("SEC-JWT-01: Valid user token is generated and passes validation")
    public void testValidTokenPassesValidation() {
        User user = new User();
        user.setId(501L);
        user.setEmail("secuser@example.com");
        user.setFirstName("Sec");
        user.setLastName("User");
        user.setPassword("hashed");
        user.setRole(Role.USER);

        UserPrincipal principal = UserPrincipal.create(user);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        assertThat(token).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo("secuser@example.com");
    }

    @Test
    @DisplayName("SEC-JWT-02: Null, empty, and blank tokens are safely rejected without error")
    public void testBlankTokenRejection() {
        assertThat(jwtTokenProvider.validateToken(null)).isFalse();
        assertThat(jwtTokenProvider.validateToken("")).isFalse();
        assertThat(jwtTokenProvider.validateToken("   ")).isFalse();

        assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("SEC-JWT-03: Tampered token payload or signature is strictly rejected")
    public void testTamperedTokenRejection() {
        User user = new User();
        user.setId(502L);
        user.setEmail("tamper@example.com");
        user.setRole(Role.USER);

        UserPrincipal principal = UserPrincipal.create(user);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        // Tamper with the last character of the signature
        String tamperedToken = token.substring(0, token.length() - 2) + "xx";

        assertThat(jwtTokenProvider.validateToken(tamperedToken)).isFalse();
    }

    @Test
    @DisplayName("SEC-JWT-04: Unsigned token or algorithm confusion (alg: none) is strictly rejected")
    public void testUnsignedTokenRejection() {
        // Construct header {"alg":"none","typ":"JWT"} -> eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0
        // Payload {"sub":"admin@example.com","role":"ADMIN"} -> eyJzdWIiOiJhZG1pbkBleGFtcGxlLmNvbSIsInJvbGUiOiJBRE1JTiJ9
        String unsignedToken = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJhZG1pbkBleGFtcGxlLmNvbSIsInJvbGUiOiJBRE1JTiJ9.";

        assertThat(jwtTokenProvider.validateToken(unsignedToken)).isFalse();
    }

    // -------------------------------------------------------------
    // 2. GATEWAY HEADER SANITIZATION & SPOOFING DEFENSE
    // -------------------------------------------------------------

    @Test
    @DisplayName("SEC-HDR-01: Untrusted external headers are dropped by SanitizedHeaderHttpServletRequestWrapper")
    public void testUntrustedHeadersAreStripped() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Internal-Service-Key", "forged-secret-key");
        request.addHeader("X-Tenant-ID", "999");
        request.addHeader("X-Caller-Service", "fake-microservice");
        request.addHeader("X-User-Roles", "ROLE_SUPER_ADMIN");
        request.addHeader("X-Gateway-Route", "/internal/admin");
        request.addHeader("Authorization", "Bearer valid-token");
        request.addHeader("Content-Type", "application/json");

        SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);

        // Forged internal headers must return null
        assertThat(wrapper.getHeader("X-Internal-Service-Key")).isNull();
        assertThat(wrapper.getHeader("X-Tenant-ID")).isNull();
        assertThat(wrapper.getHeader("X-Caller-Service")).isNull();
        assertThat(wrapper.getHeader("X-User-Roles")).isNull();
        assertThat(wrapper.getHeader("X-Gateway-Route")).isNull();

        // Legitimate headers must be preserved
        assertThat(wrapper.getHeader("Authorization")).isEqualTo("Bearer valid-token");
        assertThat(wrapper.getHeader("Content-Type")).isEqualTo("application/json");

        // Header name enumeration must exclude all untrusted headers
        List<String> names = Collections.list(wrapper.getHeaderNames());
        assertThat(names).contains("Authorization", "Content-Type");
        assertThat(names).doesNotContain("X-Internal-Service-Key", "X-Tenant-ID", "X-Caller-Service", "X-User-Roles");
    }

    @Test
    @DisplayName("SEC-HDR-02: Header values containing CRLF control characters are sanitized")
    public void testHeaderValueCRLFStripping() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Custom-Test", "value\r\nInjected-Header: evil");

        SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);
        String sanitized = wrapper.getHeader("X-Custom-Test");

        assertThat(sanitized).doesNotContain("\r");
        assertThat(sanitized).doesNotContain("\n");
        assertThat(sanitized).isEqualTo("valueInjected-Header: evil");
    }

    // -------------------------------------------------------------
    // 3. OUTBOUND NETWORK SECURITY & SSRF DEFENSE
    // -------------------------------------------------------------

    @Test
    @DisplayName("SEC-SSRF-01: OutboundNetworkSecurityService strictly blocks loopback and local addresses")
    public void testOutboundBlocksLoopback() {
        URI loopbackUri = URI.create("http://127.0.0.1:8080/internal/status");
        URI localhostUri = URI.create("http://localhost:8080/internal/status");

        assertThatThrownBy(() -> outboundNetworkSecurityService.validateDestination(loopbackUri, null, "webhook"))
                .isInstanceOf(com.hyrrapp.common.exception.BusinessException.class);

        assertThatThrownBy(() -> outboundNetworkSecurityService.validateDestination(localhostUri, null, "webhook"))
                .isInstanceOf(com.hyrrapp.common.exception.BusinessException.class);
    }

    @Test
    @DisplayName("SEC-SSRF-02: OutboundNetworkSecurityService strictly blocks cloud metadata (169.254.169.254)")
    public void testOutboundBlocksCloudMetadata() {
        URI metadataUri = URI.create("http://169.254.169.254/latest/meta-data/");

        assertThatThrownBy(() -> outboundNetworkSecurityService.validateDestination(metadataUri, null, "calendar"))
                .isInstanceOf(com.hyrrapp.common.exception.BusinessException.class);
    }

    @Test
    @DisplayName("SEC-SSRF-03: OutboundNetworkSecurityService rejects user-info in URI and disallowed ports")
    public void testOutboundRejectsUserInfoAndDisallowedPorts() {
        URI userInfoUri = URI.create("https://admin:password@api.example.com/webhook");
        assertThatThrownBy(() -> outboundNetworkSecurityService.validateDestination(userInfoUri, null, "webhook"))
                .isInstanceOf(com.hyrrapp.common.exception.BusinessException.class)
                .hasMessageContaining("user credentials");

        URI disallowedPortUri = URI.create("https://api.example.com:22/ssh");
        assertThatThrownBy(() -> outboundNetworkSecurityService.validateDestination(disallowedPortUri, null, "webhook"))
                .isInstanceOf(com.hyrrapp.common.exception.BusinessException.class)
                .hasMessageContaining("port 22");
    }

    // -------------------------------------------------------------
    // 4. FILE UPLOAD & PATH TRAVERSAL DEFENSE
    // -------------------------------------------------------------

    @Test
    @DisplayName("SEC-FILE-01: Uploads with path traversal or disallowed extensions are rejected")
    public void testFileUploadPathTraversalRejection() {
        if (companyDocumentService == null) return;

        // Path traversal attack in filename
        MockMultipartFile traversalFile = new MockMultipartFile(
                "file",
                "../../etc/passwd.pdf",
                "application/pdf",
                "%PDF-1.4 test content".getBytes()
        );

        assertThatThrownBy(() -> companyDocumentService.uploadDocument(this.testCompanyId, "VERIFICATION_DOCUMENT", traversalFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("path traversal");

        // Disallowed executable extension
        MockMultipartFile executableFile = new MockMultipartFile(
                "file",
                "malicious.sh",
                "application/x-sh",
                "#!/bin/bash echo pwned".getBytes()
        );

        assertThatThrownBy(() -> companyDocumentService.uploadDocument(this.testCompanyId, "VERIFICATION_DOCUMENT", executableFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported document file format");

        // Empty file rejection
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        assertThatThrownBy(() -> companyDocumentService.uploadDocument(this.testCompanyId, "VERIFICATION_DOCUMENT", emptyFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("empty");
    }
}
