package com.hyrrapp.modules.support.chat;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.chat.controller.SupportChatController;
import com.hyrrapp.modules.support.chat.dto.CreateChatSessionRequest;
import com.hyrrapp.modules.support.chat.dto.ChatSessionDto;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportChatControllerIdentityTest {
    @Mock private SupportChatService chatService;
    @Mock private UserRepository userRepository;

    private SupportChatController controller;

    @BeforeEach
    void setUp() {
        controller = new SupportChatController(chatService, userRepository);
    }

    @Test
    void rejectsMissingAuthenticationInsteadOfInventingCustomerIdentity() {
        assertThatThrownBy(() -> controller.createSession(
                CreateChatSessionRequest.builder().subject("Help").initialMessage("Need help").build(), null))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chatService);
    }

    @Test
    void rejectsPrincipalWhoseEmailDoesNotMatchPersistedAccount() {
        User persisted = User.builder().id(15L).email("owner@example.test").name("Owner")
                .firstName("Real").lastName("Owner").active(true).deleted(false).build();
        when(userRepository.findById(15L)).thenReturn(Optional.of(persisted));
        var authentication = authenticatedUser(15L, "different@example.test");

        assertThatThrownBy(() -> controller.createSession(
                CreateChatSessionRequest.builder().subject("Help").initialMessage("Need help").build(), authentication))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chatService);
    }

    @Test
    void createsChatWithIdentityAndContactDetailsFromActivePersistedAccount() {
        User persisted = User.builder().id(16L).email("owner@example.test").name("Owner Name")
                .firstName("Owner").lastName("Name").active(true).deleted(false).build();
        when(userRepository.findById(16L)).thenReturn(Optional.of(persisted));
        when(chatService.createSession(any(), eq(16L), eq("owner@example.test"), eq("Owner Name")))
                .thenReturn(ChatSessionDto.builder().sessionId("CHAT-ABC12345").build());

        var response = controller.createSession(
                CreateChatSessionRequest.builder().subject("Help").initialMessage("Need help").build(),
                authenticatedUser(16L, "owner@example.test"));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        verify(chatService).createSession(any(), eq(16L), eq("owner@example.test"), eq("Owner Name"));
    }

    private UsernamePasswordAuthenticationToken authenticatedUser(Long id, String email) {
        UserPrincipal principal = UserPrincipal.builder().id(id).email(email).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"))).build();
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }
}
