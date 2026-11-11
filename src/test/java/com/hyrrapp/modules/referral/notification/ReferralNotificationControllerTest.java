package com.hyrrapp.modules.referral.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.controller.ReferralNotificationController;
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
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Referral Notification Controller Test")
class ReferralNotificationControllerTest {

    @Mock
    private ReferralNotificationDeliveryService notificationDeliveryService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralNotificationController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private User testUser;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();

        testUser = User.builder()
                .id(100L)
                .email("user@example.com")
                .name("Test User")
                .build();

        authentication = new TestingAuthenticationToken("user@example.com", "password", "ROLE_USER");
    }

    @Test
    @DisplayName("GET /api/v1/referrals/notifications - returns paginated notifications")
    void shouldGetReferralNotifications() throws Exception {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));

        NotificationResponse responseDto = NotificationResponse.builder()
                .id(1L)
                .type(NotificationType.REFERRAL_SUBMITTED)
                .title("Referral Submitted")
                .message("Your referral has been submitted")
                .build();

        when(notificationDeliveryService.getUserReferralNotifications(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(responseDto)));

        mockMvc.perform(get("/api/v1/referrals/notifications")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(1L))
                .andExpect(jsonPath("$.data.content[0].type").value("REFERRAL_SUBMITTED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/notifications/unread-count - returns unread notification count")
    void shouldGetUnreadCount() throws Exception {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(notificationDeliveryService.getUnreadReferralNotificationCount(100L)).thenReturn(3L);

        mockMvc.perform(get("/api/v1/referrals/notifications/unread-count")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(3L));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/notifications/{id}/read - marks notification as read")
    void shouldMarkAsRead() throws Exception {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));

        NotificationResponse responseDto = NotificationResponse.builder()
                .id(1L)
                .type(NotificationType.REFERRAL_SUBMITTED)
                .title("Referral Submitted")
                .status(com.hyrrapp.modules.notification.entity.NotificationStatus.READ)
                .build();

        when(notificationDeliveryService.markReferralNotificationAsRead(1L, 100L))
                .thenReturn(responseDto);

        mockMvc.perform(put("/api/v1/referrals/notifications/1/read")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("READ"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/notifications/read-all - marks all notifications as read")
    void shouldMarkAllAsRead() throws Exception {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(notificationDeliveryService.markAllReferralNotificationsAsRead(100L)).thenReturn(4);

        mockMvc.perform(put("/api/v1/referrals/notifications/read-all")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.updatedCount").value(4));
    }
}

