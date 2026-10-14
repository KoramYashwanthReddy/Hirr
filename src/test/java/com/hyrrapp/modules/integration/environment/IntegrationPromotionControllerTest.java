package com.hyrrapp.modules.integration.environment;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.controller.IntegrationPromotionController;
import com.hyrrapp.modules.integration.environment.dto.ExecutePromotionRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewResponse;
import com.hyrrapp.modules.integration.environment.dto.PromotionResultDto;
import com.hyrrapp.modules.integration.environment.model.PromotionStatus;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigPromotionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationPromotionControllerTest {

    @Mock
    private IntegrationConfigPromotionService promotionService;

    @InjectMocks
    private IntegrationPromotionController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("lead@hyrrapp.com")
                .build();
    }

    @Test
    @DisplayName("POST /promotions/preview returns preview response")
    void previewPromotion_success() {
        PromotionPreviewRequest req = PromotionPreviewRequest.builder()
                .sourceEnvId(1L)
                .targetEnvId(2L)
                .instanceId(10L)
                .build();

        PromotionPreviewResponse respData = PromotionPreviewResponse.builder()
                .sourceEnvId(1L)
                .targetEnvId(2L)
                .instanceId(10L)
                .promotionAllowed(true)
                .eligibilityReason("Eligible")
                .build();

        when(promotionService.previewPromotion(principal, req)).thenReturn(respData);

        ApiResponse<PromotionPreviewResponse> resp = controller.previewPromotion(principal, req);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData().isPromotionAllowed()).isTrue();
    }

    @Test
    @DisplayName("POST /promotions/execute executes promotion successfully")
    void executePromotion_success() {
        ExecutePromotionRequest req = ExecutePromotionRequest.builder()
                .sourceEnvId(1L)
                .targetEnvId(2L)
                .instanceId(10L)
                .confirmProductionPromotion(true)
                .build();

        PromotionResultDto resDto = PromotionResultDto.builder()
                .promotionId(100L)
                .status(PromotionStatus.COMPLETED)
                .changeSummary("Promoted v1 -> v2")
                .build();

        when(promotionService.executePromotion(principal, req)).thenReturn(resDto);

        ApiResponse<PromotionResultDto> resp = controller.executePromotion(principal, req);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData().getStatus()).isEqualTo(PromotionStatus.COMPLETED);
    }

    @Test
    @DisplayName("Unauthenticated request to promotions endpoint throws AccessDeniedException")
    void unauthenticated_rejected() {
        assertThrows(AccessDeniedException.class, () ->
                controller.previewPromotion(null, new PromotionPreviewRequest()));
    }
}
