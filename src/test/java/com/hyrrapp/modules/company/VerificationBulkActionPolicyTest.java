package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.BulkActionRequest;
import com.hyrrapp.modules.company.entity.VerificationBulkActionType;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkItemResultRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkOperationRepository;
import com.hyrrapp.modules.company.service.VerificationBulkItemExecutor;
import com.hyrrapp.modules.company.service.impl.VerificationBulkActionServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@DisplayName("Module 19: Verification Bulk Action Policy & Input Validation Tests")
public class VerificationBulkActionPolicyTest {

    private UserRepository userRepository;
    private CompanyVerificationCaseRepository caseRepository;
    private VerificationBulkOperationRepository bulkOperationRepository;
    private VerificationBulkItemResultRepository bulkItemResultRepository;
    private VerificationBulkItemExecutor itemExecutor;
    private VerificationBulkActionServiceImpl bulkActionService;

    @BeforeEach
    void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        caseRepository = Mockito.mock(CompanyVerificationCaseRepository.class);
        bulkOperationRepository = Mockito.mock(VerificationBulkOperationRepository.class);
        bulkItemResultRepository = Mockito.mock(VerificationBulkItemResultRepository.class);
        itemExecutor = Mockito.mock(VerificationBulkItemExecutor.class);
        ObjectMapper objectMapper = new ObjectMapper();

        bulkActionService = new VerificationBulkActionServiceImpl(
                userRepository,
                caseRepository,
                bulkOperationRepository,
                bulkItemResultRepository,
                itemExecutor,
                objectMapper
        );
    }

    @Test
    @DisplayName("Reject request when caller is null or not found")
    void shouldRejectWhenUserNotFound() {
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.empty());

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(List.of(1L, 2L))
                .build();

        assertThrows(RuntimeException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@example.com"));
    }

    @Test
    @DisplayName("Reject request when caller does not have administrative role")
    void shouldRejectWhenUserNotAdmin() {
        User companyOwner = User.builder()
                .id(10L)
                .email("owner@company.com")
                .role(Role.COMPANY_OWNER)
                .build();

        when(userRepository.findByEmail("owner@company.com")).thenReturn(Optional.of(companyOwner));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(List.of(1L, 2L))
                .build();

        assertThrows(AccessDeniedException.class, () ->
                bulkActionService.executeBulkAction(request, "owner@company.com"));
    }

    @Test
    @DisplayName("Reject request when action is null")
    void shouldRejectWhenActionNull() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(null)
                .caseIds(List.of(1L))
                .build();

        assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));
    }

    @Test
    @DisplayName("Reject request when caseIds is empty")
    void shouldRejectWhenCaseIdsEmpty() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(Collections.emptyList())
                .build();

        assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));
    }

    @Test
    @DisplayName("Enforce maximum batch size limit of 100 items")
    void shouldRejectWhenBatchSizeExceedsLimit() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        List<Long> largeList = new ArrayList<>();
        for (long i = 1; i <= 101; i++) {
            largeList.add(i);
        }

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(largeList)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));

        assertTrue(ex.getMessage().contains("exceeds maximum limit"));
    }

    @Test
    @DisplayName("Reject bulk reject without mandatory rejection reason")
    void shouldRejectBulkRejectWithoutReason() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.REJECT)
                .caseIds(List.of(1L, 2L))
                .reason("   ") // blank
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));

        assertTrue(ex.getMessage().contains("Rejection reason is mandatory"));
    }

    @Test
    @DisplayName("Reject bulk correction request without mandatory details")
    void shouldRejectBulkCorrectionWithoutReason() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.REQUEST_CORRECTIONS)
                .caseIds(List.of(1L, 2L))
                .reason(null)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));

        assertTrue(ex.getMessage().contains("Correction details and reason are mandatory"));
    }

    @Test
    @DisplayName("Reject bulk reviewer assignment when target reviewer is not found or not reviewer")
    void shouldRejectBulkAssignWhenReviewerInvalid() {
        User admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).build();
        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));

        User standardUser = User.builder().id(99L).email("user@gmail.com").role(Role.USER).build();
        when(userRepository.findById(99L)).thenReturn(Optional.of(standardUser));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(1L, 2L))
                .targetReviewerUserId(99L)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                bulkActionService.executeBulkAction(request, "admin@hyrr.com"));

        assertTrue(ex.getMessage().contains("not an authorized verification reviewer"));
    }
}
