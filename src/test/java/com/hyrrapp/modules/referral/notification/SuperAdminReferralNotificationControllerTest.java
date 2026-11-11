package com.hyrrapp.modules.referral.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.controller.SuperAdminReferralNotificationController;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationCatalogItemResponse;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationLogResponse;
import com.hyrrapp.modules.referral.notification.service.ReferralNotificationDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("SuperAdmin Referral Notification Controller Test")
class SuperAdminReferralNotificationControllerTest {

    @Mock
    private ReferralNotificationDeliveryService notificationDeliveryService;

    @InjectMocks
    private SuperAdminReferralNotificationController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/notifications/catalog - returns catalog items")
    void shouldGetCatalog() throws Exception {
        ReferralNotificationCatalogItemResponse item = ReferralNotificationCatalogItemResponse.builder()
                .name("REFERRAL_SUBMITTED")
                .notificationType(NotificationType.REFERRAL_SUBMITTED)
                .category("REFERRAL")
                .privacyTier("REFERRER_CONFIDENTIAL")
                .emailPermitted(true)
                .defaultTitle("Referral Submitted")
                .build();

        when(notificationDeliveryService.getCatalogItems()).thenReturn(List.of(item));

        mockMvc.perform(get("/api/v1/superadmin/referrals/notifications/catalog")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].name").value("REFERRAL_SUBMITTED"))
                .andExpect(jsonPath("$.data[0].privacyTier").value("REFERRER_CONFIDENTIAL"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/notifications/delivery-logs - returns delivery logs")
    void shouldGetDeliveryLogs() throws Exception {
        ReferralNotificationLogResponse logResponse = ReferralNotificationLogResponse.builder()
                .id(1L)
                .eventId("evt-123")
                .notificationType(NotificationType.REFERRAL_SUBMITTED)
                .recipientUserId(100L)
                .inAppDelivered(true)
                .emailStatus("QUEUED")
                .build();

        when(notificationDeliveryService.searchDeliveryLogs(eq("tenant-a"), eq("evt-123"), eq(NotificationType.REFERRAL_SUBMITTED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(logResponse)));

        mockMvc.perform(get("/api/v1/superadmin/referrals/notifications/delivery-logs")
                        .param("tenantId", "tenant-a")
                        .param("eventId", "evt-123")
                        .param("notificationType", "REFERRAL_SUBMITTED")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventId").value("evt-123"))
                .andExpect(jsonPath("$.data.content[0].emailStatus").value("QUEUED"));
    }
}

