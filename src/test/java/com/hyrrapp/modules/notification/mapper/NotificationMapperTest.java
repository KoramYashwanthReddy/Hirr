package com.hyrrapp.modules.notification.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMapperTest {

    @Test
    @DisplayName("NotificationMapper: should map entity to NotificationResponse")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        Notification notification = Notification.builder()
                .id(101L)
                .user(User.builder().id(1L).email("user@example.com").build())
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Status Updated")
                .message("Your application at Google moved to INTERVIEW.")
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .relatedResourceId(42L)
                .createdAt(now)
                .readAt(null)
                .build();

        NotificationResponse response = NotificationMapper.toResponse(notification);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(101L);
        assertThat(response.getType()).isEqualTo(NotificationType.APPLICATION_STATUS_CHANGED);
        assertThat(response.getTitle()).isEqualTo("Application Status Updated");
        assertThat(response.getMessage()).isEqualTo("Your application at Google moved to INTERVIEW.");
        assertThat(response.getStatus()).isEqualTo(NotificationStatus.UNREAD);
        assertThat(response.getRelatedResourceType()).isEqualTo(RelatedResourceType.APPLICATION);
        assertThat(response.getRelatedResourceId()).isEqualTo(42L);
        assertThat(response.getCreatedAt()).isEqualTo(now);
        assertThat(response.getReadAt()).isNull();
    }

    @Test
    @DisplayName("NotificationMapper: should return null when mapping null entity")
    void testToResponseNull() {
        assertThat(NotificationMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("NotificationMapper: should map list of notifications")
    void testToResponseList() {
        Notification notification = Notification.builder()
                .id(1L)
                .type(NotificationType.GENERAL)
                .title("Welcome")
                .message("Welcome to HYRRAPP")
                .status(NotificationStatus.READ)
                .build();

        List<NotificationResponse> list = NotificationMapper.toResponseList(List.of(notification));
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("Welcome");

        assertThat(NotificationMapper.toResponseList(null)).isEmpty();
        assertThat(NotificationMapper.toResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("NotificationMapper: should map Page to PageResponse")
    void testToPageResponse() {
        Notification notification = Notification.builder()
                .id(1L)
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview Scheduled")
                .message("Interview scheduled for tomorrow")
                .status(NotificationStatus.UNREAD)
                .build();

        Page<Notification> page = new PageImpl<>(List.of(notification), PageRequest.of(0, 10), 1);
        PageResponse<NotificationResponse> pageResponse = NotificationMapper.toPageResponse(page);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getPage()).isEqualTo(0);
        assertThat(pageResponse.getSize()).isEqualTo(10);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1L);
        assertThat(pageResponse.getTotalPages()).isEqualTo(1);
        assertThat(pageResponse.isFirst()).isTrue();
        assertThat(pageResponse.isLast()).isTrue();

        assertThat(NotificationMapper.toPageResponse(null)).isNull();
    }
}
