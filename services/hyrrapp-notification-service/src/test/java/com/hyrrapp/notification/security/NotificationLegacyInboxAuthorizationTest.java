package com.hyrrapp.notification.security;

import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.repository.NotificationEventRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
class NotificationLegacyInboxAuthorizationTest {

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    @Autowired private WebApplicationContext context;
    @Autowired private NotificationEventRepository events;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity()).build();
        events.deleteAll();
    }

    @Test
    void legacyEmailReadRequiresAuthenticationAndExactRecipient() throws Exception {
        save("alice@example.com", 11L, 10L, "Alice only");

        mvc.perform(get("/api/v1/notifications").param("email", "alice@example.com"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications")
                        .header("X-User-Id", "11")
                        .header("X-User-Email", "alice@example.com")
                        .param("email", "alice@example.com"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token(12L, "bob@example.com", 10L))
                        .param("email", "alice@example.com"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token(11L, "alice@example.com", 10L))
                        .param("email", "alice@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("Alice only"));
    }

    @Test
    void legacyEmailReadRetainsBoundedPagination() throws Exception {
        save("alice@example.com", 11L, 10L, "First");
        save("alice@example.com", 11L, 10L, "Second");

        mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token(11L, "alice@example.com", 10L))
                        .param("email", "alice@example.com")
                        .param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void legacyEmailReadIsScopedToUserAndTenantIncludingUnscopedEvents() throws Exception {
        save("alice@example.com", 11L, 10L, "Own tenant");
        save("alice@example.com", 11L, 20L, "Other tenant");
        save("alice@example.com", 12L, 10L, "Other user");
        save("alice@example.com", null, null, "Legacy global");

        mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token(11L, "alice@example.com", 10L))
                        .param("email", "alice@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
        mvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token(11L, "alice@example.com", null))
                        .param("email", "alice@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Legacy global"));
    }

    @Test
    void legacyPutRequiresRecipientAndTenantWithoutBreakingOwnMutation() throws Exception {
        NotificationEvent own = save("alice@example.com", 11L, 10L, "Own event");
        NotificationEvent otherUser = save("bob@example.com", 12L, 10L, "Other user event");
        NotificationEvent otherTenant = save("alice@example.com", 11L, 20L, "Other tenant event");

        mvc.perform(put("/api/v1/notifications/" + own.getId() + "/read"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/notifications/" + otherUser.getId() + "/read")
                        .header("Authorization", token(11L, "alice@example.com", 10L)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/notifications/" + otherTenant.getId() + "/read")
                        .header("Authorization", token(11L, "alice@example.com", 10L)))
                .andExpect(status().isNotFound());
        assertThat(events.findById(otherUser.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationEvent.Status.DELIVERED);
        assertThat(events.findById(otherTenant.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationEvent.Status.DELIVERED);

        mvc.perform(put("/api/v1/notifications/" + own.getId() + "/read")
                        .header("Authorization", token(11L, "alice@example.com", 10L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
        assertThat(events.findById(own.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationEvent.Status.READ);
    }

    private NotificationEvent save(String email, Long userId, Long tenantId, String title) {
        return events.save(NotificationEvent.builder()
                .recipientEmail(email).userId(userId).tenantId(tenantId)
                .title(title).message("Synthetic test message")
                .channel(NotificationEvent.Channel.IN_APP)
                .status(NotificationEvent.Status.DELIVERED).build());
    }

    private String token(Long userId, String email, Long companyId) {
        var builder = Jwts.builder().subject(email).claim("userId", userId)
                .claim("email", email).claim("role", "USER")
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 3_600_000));
        if (companyId != null) builder.claim("companyId", companyId);
        return "Bearer " + builder.signWith(Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }
}
