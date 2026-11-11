package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditMigrationRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationExceptionDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationRunDto;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditMigrationExceptionRequest;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditMigrationVerificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralCreditMigrationControllerTest {

    @Mock
    private ReferralCreditMigrationVerificationService migrationVerificationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralCreditMigrationController controller;

    @Test
    @DisplayName("POST /api/v1/referral-credits-migration/runs executes migration and verification run")
    void shouldExecuteMigrationAndVerificationRun() {
        ExecuteCreditMigrationRequest request = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.DRY_RUN)
                .companyId(100L)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-CTRL-001")
                .build();

        ReferralCreditMigrationRunDto dto = ReferralCreditMigrationRunDto.builder()
                .runReference("MIG-RUN-CTRL001")
                .executionMode(MigrationExecutionMode.DRY_RUN)
                .status(MigrationRunStatus.COMPLETED)
                .companyId(100L)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-CTRL-001")
                .recordsExamined(5)
                .legacyMonetaryPreservedCount(3)
                .authoritativeCreditVerifiedCount(2)
                .monetaryTotalsByCurrency(Map.of("USD", new BigDecimal("4500.00")))
                .build();

        when(migrationVerificationService.executeMigrationAndVerification(request, authentication)).thenReturn(dto);

        ResponseEntity<ApiResponse<ReferralCreditMigrationRunDto>> response =
                controller.executeMigrationAndVerification(request, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getRunReference()).isEqualTo("MIG-RUN-CTRL001");
        assertThat(response.getBody().getData().getLegacyMonetaryPreservedCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("GET /runs, GET /runs/{ref}, GET /exceptions, and POST /exceptions/{ref}/resolve delegate accurately")
    void shouldListAndResolveMigrationRunsAndExceptions() {
        ReferralCreditMigrationRunDto runDto = ReferralCreditMigrationRunDto.builder()
                .runReference("MIG-RUN-100")
                .executionMode(MigrationExecutionMode.VERIFICATION_ONLY)
                .status(MigrationRunStatus.COMPLETED)
                .companyId(100L)
                .build();

        ReferralCreditMigrationExceptionDto exceptionDto = ReferralCreditMigrationExceptionDto.builder()
                .exceptionReference("MIG-EX-100")
                .companyId(100L)
                .recordClassification(HistoricalRecordClassification.HISTORICAL_REWARD_PROMISE)
                .exceptionCategory(MigrationExceptionCategory.UNAPPROVED_CONVERSION_CANDIDATE)
                .resolutionStatus(MigrationExceptionResolutionStatus.RESOLVED_PRESERVE_MONETARY)
                .build();

        when(migrationVerificationService.getMigrationRun("MIG-RUN-100", authentication)).thenReturn(runDto);
        when(migrationVerificationService.listMigrationRuns(100L, authentication)).thenReturn(List.of(runDto));
        when(migrationVerificationService.listMigrationExceptions(100L, MigrationExceptionResolutionStatus.OPEN, authentication))
                .thenReturn(List.of(exceptionDto));

        ResolveCreditMigrationExceptionRequest resolveReq = ResolveCreditMigrationExceptionRequest.builder()
                .resolutionStatus(MigrationExceptionResolutionStatus.RESOLVED_PRESERVE_MONETARY)
                .resolutionNotes("Keep monetary")
                .build();
        when(migrationVerificationService.resolveMigrationException("MIG-EX-100", resolveReq, authentication))
                .thenReturn(exceptionDto);

        assertThat(controller.getMigrationRun("MIG-RUN-100", authentication).getBody().getData().getRunReference())
                .isEqualTo("MIG-RUN-100");
        assertThat(controller.listMigrationRuns(100L, authentication).getBody().getData()).hasSize(1);
        assertThat(controller.listMigrationExceptions(100L, MigrationExceptionResolutionStatus.OPEN, authentication).getBody().getData())
                .hasSize(1);
        assertThat(controller.resolveMigrationException("MIG-EX-100", resolveReq, authentication).getBody().getData().getResolutionStatus())
                .isEqualTo(MigrationExceptionResolutionStatus.RESOLVED_PRESERVE_MONETARY);
    }
}
