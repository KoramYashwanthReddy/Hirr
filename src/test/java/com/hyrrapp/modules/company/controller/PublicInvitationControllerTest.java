package com.hyrrapp.modules.company.controller;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicInvitationControllerTest {

    @Mock
    private CompanyInvitationRepository invitationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository memberRepository;

    @InjectMocks
    private PublicInvitationController publicInvitationController;

    private Company testCompany;
    private CompanyInvitation testInvitation;

    @BeforeEach
    void setUp() {
        testCompany = Company.builder()
                .id(10L)
                .name("Acme Corp")
                .build();

        testInvitation = CompanyInvitation.builder()
                .id(1L)
                .token("VALID_TOKEN_123")
                .company(testCompany)
                .email("invitee@acme.com")
                .role(CompanyRole.RECRUITER)
                .status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();
    }

    @Test
    @DisplayName("Validate Invitation Token - Valid Active Token")
    void validateInvitationToken_Valid() {
        when(invitationRepository.findByToken("VALID_TOKEN_123")).thenReturn(Optional.of(testInvitation));
        when(userRepository.findByEmail("invitee@acme.com")).thenReturn(Optional.empty());

        var response = publicInvitationController.validateInvitationToken("VALID_TOKEN_123");

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().getData().isValid());
        assertEquals("Acme Corp", response.getBody().getData().getCompanyName());
        assertEquals("invitee@acme.com", response.getBody().getData().getInvitedEmail());
        assertTrue(response.getBody().getData().isRequiresAccountCreation());
    }

    @Test
    @DisplayName("Validate Invitation Token - Invalid Non-existent Token")
    void validateInvitationToken_Invalid() {
        when(invitationRepository.findByToken("INVALID_TOKEN")).thenReturn(Optional.empty());

        var response = publicInvitationController.validateInvitationToken("INVALID_TOKEN");

        assertNotNull(response);
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getData().isValid());
        assertTrue(response.getBody().getData().getStatusMessage().contains("could not be verified"));
    }
}
