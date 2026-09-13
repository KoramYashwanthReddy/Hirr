package com.hyrrapp.modules.auth.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    @Test
    @DisplayName("Should map User entity to UserResponse with all fields")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        User user = User.builder()
                .id(1L)
                .name("John Doe")
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .password("super-secret-password-hash")
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .createdAt(now)
                .updatedAt(now)
                .build();

        UserResponse response = UserMapper.toResponse(user);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("John Doe");
        assertThat(response.getFirstName()).isEqualTo("John");
        assertThat(response.getLastName()).isEqualTo("Doe");
        assertThat(response.getEmail()).isEqualTo("john.doe@example.com");
        assertThat(response.getRole()).isEqualTo(Role.USER);
        assertThat(response.getActive()).isTrue();
        assertThat(response.getCreatedAt()).isEqualTo(now);
        assertThat(response.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Should return null when User entity is null")
    void testToResponse_Null() {
        UserResponse response = UserMapper.toResponse(null);
        assertThat(response).isNull();
    }

    @Test
    @DisplayName("Should map list of User entities to list of UserResponse")
    void testToResponseList() {
        User user1 = User.builder().id(1L).email("user1@example.com").build();
        User user2 = User.builder().id(2L).email("user2@example.com").build();

        List<UserResponse> responses = UserMapper.toResponseList(Arrays.asList(user1, user2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getId()).isEqualTo(1L);
        assertThat(responses.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should return empty list for null or empty User list")
    void testToResponseList_EmptyOrNull() {
        assertThat(UserMapper.toResponseList(null)).isEmpty();
        assertThat(UserMapper.toResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("Should map Page of User entities to PageResponse of UserResponse")
    void testToPageResponse() {
        User user1 = User.builder().id(1L).email("user1@example.com").build();
        Page<User> page = new PageImpl<>(List.of(user1), PageRequest.of(0, 10), 1);

        PageResponse<UserResponse> pageResponse = UserMapper.toPageResponse(page);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getPage()).isEqualTo(0);
        assertThat(pageResponse.getSize()).isEqualTo(10);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1);
        assertThat(pageResponse.getTotalPages()).isEqualTo(1);
        assertThat(pageResponse.isFirst()).isTrue();
        assertThat(pageResponse.isLast()).isTrue();
    }

    @Test
    @DisplayName("Should return empty PageResponse when page is null")
    void testToPageResponse_Null() {
        PageResponse<UserResponse> pageResponse = UserMapper.toPageResponse(null);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).isEmpty();
        assertThat(pageResponse.getTotalElements()).isEqualTo(0);
    }
}
