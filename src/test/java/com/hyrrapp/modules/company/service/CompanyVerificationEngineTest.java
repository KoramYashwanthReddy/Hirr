package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.company.repository.VerificationEventRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CompanyVerificationEngineTest {

    @Mock
    private CompanyVerificationRepository verificationRepository;

    @Mock
    private VerificationEventRepository eventRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @InjectMocks
    private CompanyVerificationEngine verificationEngine;

    private Company testCompany;
    private CompanyVerification verification;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Corp")
                .email("admin@acme.com")
                .build();

        verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.SUBMITTED)
                .build();

        when(verificationRepository.save(any(CompanyVerification.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Valid transition — SUBMITTED to UNDER_REVIEW")
    void testValidTransition() {
        CompanyVerification result = verificationEngine.transitionState(verification, VerificationStatus.UNDER_REVIEW, "admin@hyrrapp.com", "Routing to review queue");

        assertEquals(VerificationStatus.UNDER_REVIEW, result.getStatus());
        verify(eventRepository, times(1)).save(any());
        verify(auditLogService, times(1)).logAction(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Illegal transition — REJECTED directly to APPROVED must throw exception")
    void testIllegalTransitionFromRejected() {
        verification.setStatus(VerificationStatus.REJECTED);

        assertThrows(BadRequestException.class, () -> {
            verificationEngine.transitionState(verification, VerificationStatus.APPROVED, "admin@hyrrapp.com", "Attempting illegal direct approval");
        });
    }
}
