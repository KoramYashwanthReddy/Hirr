package com.hyrrapp.modules.notification.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class NotificationControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        notificationPreferenceRepository.deleteAll();
        String fixtureSuffix = java.util.UUID.randomUUID().toString().substring(0, 8);

        userA = userRepository.save(User.builder()
                .name("Alice Smith")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice.notification." + fixtureSuffix + "@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        userB = userRepository.save(User.builder()
                .name("Bob Jones")
                .firstName("Bob")
                .lastName("Jones")
                .email("bob.notification." + fixtureSuffix + "@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        tokenA = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userA));
        tokenB = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userB));
    }

    private Notification createNotification(User user, NotificationType type, String title, NotificationStatus status) {
        return notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .message("Message for " + title)
                .status(status)
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .relatedResourceId(100L)
                .build());
    }

    @Test
    @DisplayName("GET /api/notifications: returns paginated notifications for current user")
    void testGetNotifications() throws Exception {
        createNotification(userA, NotificationType.APPLICATION_CREATED, "App 1", NotificationStatus.UNREAD);
        createNotification(userA, NotificationType.APPLICATION_STATUS_CHANGED, "App 2", NotificationStatus.READ);
        createNotification(userB, NotificationType.GENERAL, "User B Note", NotificationStatus.UNREAD);

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].title").exists());
    }

    @Test
    @DisplayName("GET /api/notifications/unread: returns only unread notifications")
    void testGetUnreadNotifications() throws Exception {
        createNotification(userA, NotificationType.APPLICATION_CREATED, "Unread 1", NotificationStatus.UNREAD);
        createNotification(userA, NotificationType.APPLICATION_STATUS_CHANGED, "Read 1", NotificationStatus.READ);

        mockMvc.perform(get("/api/notifications/unread")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Unread 1"))
                .andExpect(jsonPath("$.data.content[0].status").value("UNREAD"));
    }

    @Test
    @DisplayName("GET /api/notifications/unread-count: returns correct unread count")
    void testGetUnreadCount() throws Exception {
        createNotification(userA, NotificationType.APPLICATION_CREATED, "Unread 1", NotificationStatus.UNREAD);
        createNotification(userA, NotificationType.INTERVIEW_CREATED, "Unread 2", NotificationStatus.UNREAD);
        createNotification(userA, NotificationType.GENERAL, "Read 1", NotificationStatus.READ);
        createNotification(userB, NotificationType.GENERAL, "User B Unread", NotificationStatus.UNREAD);

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(2));
    }

    @Test
    @DisplayName("GET /api/notifications/{id}: returns notification when owned by user")
    void testGetNotificationById() throws Exception {
        Notification notification = createNotification(userA, NotificationType.INTERVIEW_CREATED, "Interview Scheduled", NotificationStatus.UNREAD);

        mockMvc.perform(get("/api/notifications/" + notification.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(notification.getId()))
                .andExpect(jsonPath("$.data.title").value("Interview Scheduled"));
    }

    @Test
    @DisplayName("GET /api/notifications/{id}: returns 404 for another user's notification (IDOR defense)")
    void testGetNotificationByIdIdor() throws Exception {
        Notification notificationB = createNotification(userB, NotificationType.GENERAL, "Secret B", NotificationStatus.UNREAD);

        mockMvc.perform(get("/api/notifications/" + notificationB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PATCH /api/notifications/{id}/read: marks notification as read")
    void testMarkAsRead() throws Exception {
        Notification notification = createNotification(userA, NotificationType.APPLICATION_CREATED, "App Created", NotificationStatus.UNREAD);

        mockMvc.perform(patch("/api/notifications/" + notification.getId() + "/read")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("READ"))
                .andExpect(jsonPath("$.data.readAt").isNotEmpty());

        Notification updated = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.READ);
        assertThat(updated.getReadAt()).isNotNull();
    }

    @Test
    @DisplayName("PATCH /api/notifications/read-all: marks all unread notifications for user as read")
    void testMarkAllAsRead() throws Exception {
        createNotification(userA, NotificationType.APPLICATION_CREATED, "A1", NotificationStatus.UNREAD);
        createNotification(userA, NotificationType.INTERVIEW_CREATED, "A2", NotificationStatus.UNREAD);
        createNotification(userB, NotificationType.GENERAL, "B1", NotificationStatus.UNREAD);

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.markedCount").value(2));

        assertThat(notificationRepository.countByUserIdAndStatus(userA.getId(), NotificationStatus.UNREAD)).isEqualTo(0);
        assertThat(notificationRepository.countByUserIdAndStatus(userB.getId(), NotificationStatus.UNREAD)).isEqualTo(1);
    }

    @Test
    @DisplayName("DELETE /api/notifications/{id}: deletes owned notification")
    void testDeleteNotification() throws Exception {
        Notification notification = createNotification(userA, NotificationType.GENERAL, "To Delete", NotificationStatus.READ);

        mockMvc.perform(delete("/api/notifications/" + notification.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(notificationRepository.findById(notification.getId())).isEmpty();
    }

    @Test
    @DisplayName("DELETE /api/notifications/{id}: returns 404 for another user's notification")
    void testDeleteNotificationIdor() throws Exception {
        Notification notificationB = createNotification(userB, NotificationType.GENERAL, "Bob's Note", NotificationStatus.UNREAD);

        mockMvc.perform(delete("/api/notifications/" + notificationB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        assertThat(notificationRepository.findById(notificationB.getId())).isPresent();
    }

    @Test
    @DisplayName("GET /api/notifications/preferences: returns default preferences when none saved")
    void testGetDefaultPreferences() throws Exception {
        mockMvc.perform(get("/api/notifications/preferences")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.applicationNotificationsEnabled").value(true));
    }

    @Test
    @DisplayName("PUT /api/notifications/preferences: updates and retrieves user preferences")
    void testUpdatePreferences() throws Exception {
        UpdateNotificationPreferenceRequest request = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(false)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(false)
                .generalNotificationsEnabled(true)
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.applicationStatusNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.data.interviewReminderNotificationsEnabled").value(false));

        NotificationPreference pref = notificationPreferenceRepository.findByUserId(userA.getId()).orElseThrow();
        assertThat(pref.isApplicationStatusNotificationsEnabled()).isFalse();
    }

    @Test
    @DisplayName("PUT /api/notifications/preferences: returns 400 on invalid request body")
    void testUpdatePreferencesValidationFailure() throws Exception {
        UpdateNotificationPreferenceRequest invalidRequest = UpdateNotificationPreferenceRequest.builder()
                .enabled(null) // missing required field
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("Unauthenticated request to /api/notifications returns 401")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
    }
}
