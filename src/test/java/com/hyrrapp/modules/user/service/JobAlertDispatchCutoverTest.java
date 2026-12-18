package com.hyrrapp.modules.user.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.store.JobAuditTrail;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.user.entity.JobAlert;
import com.hyrrapp.modules.user.repository.JobAlertRepository;
import com.hyrrapp.modules.user.service.impl.JobAlertServiceImpl;
import com.hyrrapp.modules.user.store.AlertDispatchStore;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JobAlertDispatchCutoverTest {
    private final JobAlertRepository alerts = mock(JobAlertRepository.class);
    private final JobAuditTrail audit = mock(JobAuditTrail.class);
    private final AlertDispatchStore deliveries = new AlertDispatchStore(Optional.empty(), audit);
    private final JobSearchService search = mock(JobSearchService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final JobAlertServiceImpl service = new JobAlertServiceImpl(alerts, deliveries,
            mock(UserRepository.class), search, notifications);

    private void matchingAlert() {
        var alert = JobAlert.builder().id(2L).user(User.builder().id(1L).build()).title("Java").build();
        when(alerts.findById(2L)).thenReturn(Optional.of(alert));
        when(search.searchJobs(any(), eq(1L))).thenReturn(PageResponse.<JobSearchResultDto>builder()
                .content(List.of(JobSearchResultDto.builder().id(3L).title("Java engineer").build())).build());
    }

    @Test void duplicateEvaluationSendsAndAuditsOnce() {
        matchingAlert();
        assertThat(service.evaluateAlert(2L, 1L).getNewMatchesDelivered()).isEqualTo(1);
        assertThat(service.evaluateAlert(2L, 1L).getNewMatchesDelivered()).isZero();
        verify(notifications).createNotification(any());
        verify(audit).record(eq("JOB_ALERT"), eq("USER"), eq(1L), isNull(),
                eq("JOB_ALERT_DELIVERED"), isNull(), any());
    }

    @Test void notificationFailureReleasesReservationForRetry() {
        matchingAlert();
        when(notifications.createNotification(any())).thenThrow(new IllegalStateException("Unavailable"));
        assertThatThrownBy(() -> service.evaluateAlert(2L, 1L)).hasMessage("Job alert delivery failed");
        assertThat(deliveries.wasDelivered(1L, 2L, 3L)).isFalse();
        verifyNoInteractions(audit);
        reset(notifications);
        assertThat(service.evaluateAlert(2L, 1L).getNewMatchesDelivered()).isEqualTo(1);
    }

    @Test void anotherUsersAlertCannotReserveOrSend() {
        matchingAlert();
        assertThatThrownBy(() -> service.evaluateAlert(2L, 99L)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(notifications, audit);
        assertThat(deliveries.wasDelivered(1L, 2L, 3L)).isFalse();
    }
}
