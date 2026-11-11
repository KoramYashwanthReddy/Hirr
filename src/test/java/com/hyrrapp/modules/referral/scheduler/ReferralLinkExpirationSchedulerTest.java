package com.hyrrapp.modules.referral.scheduler;

import com.hyrrapp.modules.referral.service.ReferralTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 14: Referral Link Expiration Scheduler Tests")
class ReferralLinkExpirationSchedulerTest {

    @Mock
    private ReferralTokenService tokenService;

    @InjectMocks
    private ReferralLinkExpirationScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new ReferralLinkExpirationScheduler(tokenService);
    }

    @Test
    @DisplayName("Scheduled sweep execution executes service sweep and increments metric counters")
    void testScheduleExpirationSweepExecutesAndTracksMetrics() {
        when(tokenService.sweepExpiredTokens()).thenReturn(7);

        int swept = scheduler.runExpirationSweep();

        assertEquals(7, swept);
        assertEquals(7, scheduler.getTotalSweptTokens());
        assertEquals(1, scheduler.getTotalSweepExecutions());
        verify(tokenService).sweepExpiredTokens();

        // Run second iteration
        when(tokenService.sweepExpiredTokens()).thenReturn(3);
        int sweptSecond = scheduler.runExpirationSweep();

        assertEquals(3, sweptSecond);
        assertEquals(10, scheduler.getTotalSweptTokens());
        assertEquals(2, scheduler.getTotalSweepExecutions());
    }

    @Test
    @DisplayName("Scheduler handles exceptions gracefully without rethrowing or breaking execution")
    void testSchedulerCatchesExceptionsSafely() {
        when(tokenService.sweepExpiredTokens()).thenThrow(new RuntimeException("Database timeout"));

        int swept = scheduler.runExpirationSweep();

        assertEquals(0, swept);
        assertEquals(1, scheduler.getTotalSweepExecutions());
        assertEquals(0, scheduler.getTotalSweptTokens());
    }
}

