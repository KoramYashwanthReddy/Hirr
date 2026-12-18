package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.jobs.service.JobQuotaRedisCoordinator;
import com.hyrrapp.modules.jobs.service.JobViewCounter;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JobsRedisHotPathTest {
    @Test void viewIncrementUsesRedisWithoutWritingDatabase() {
        var redis = mock(StringRedisTemplate.class);
        var jobs = mock(JobPostingRepository.class);
        var counter = new JobViewCounter(Optional.of(redis), jobs);
        ReflectionTestUtils.setField(counter, "enabled", true);
        counter.increment(42L);
        verify(redis).execute(any(RedisScript.class), eq(List.of("hirr:jobs:views:delta:42")), eq("1"));
        verifyNoInteractions(jobs);
    }

    @Test void failedFlushRestoresDeltaAtomicallyForRetry() {
        var redis = mock(StringRedisTemplate.class);
        var jobs = mock(JobPostingRepository.class);
        Cursor<String> cursor = mock(Cursor.class);
        when(redis.scan(any(ScanOptions.class))).thenReturn(cursor);
        when(cursor.hasNext()).thenReturn(true, false);
        when(cursor.next()).thenReturn("hirr:jobs:views:delta:42");
        when(redis.execute(any(RedisScript.class), anyList())).thenReturn(7L);
        when(jobs.addViewsCount(42L, 7L)).thenThrow(new IllegalStateException("Database unavailable"));
        var counter = new JobViewCounter(Optional.of(redis), jobs);
        ReflectionTestUtils.setField(counter, "enabled", true);
        counter.flush();
        verify(redis).execute(any(RedisScript.class), eq(List.of("hirr:jobs:views:delta:42")), eq("7"));
        verify(cursor).close();
    }

    @Test void disabledRedisUsesDatabaseCounter() {
        var jobs = mock(JobPostingRepository.class);
        new JobViewCounter(Optional.empty(), jobs).increment(42L);
        verify(jobs).incrementViewsCount(42L);
    }

    @Test void completedQuotaRetryDoesNotConsumeAgain() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        var call = quotaCall();
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(0L);
        var coordinator = coordinator(redis);
        assertThat(coordinator.coordinate(call)).isNull();
        verify(call, never()).proceed();
    }

    @Test void inFlightQuotaRetryFailsBeforeConsumption() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        var call = quotaCall();
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(-1L);
        assertThatThrownBy(() -> coordinator(redis).coordinate(call)).isInstanceOf(BadRequestException.class);
        verify(call, never()).proceed();
    }

    @Test void quotaCompletionIsRecordedOnlyAfterTransactionCommit() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        var call = quotaCall();
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        coordinator(redis).coordinate(call);
        var order = inOrder(call, redis);
        order.verify(call).proceed();
        order.verify(redis).execute(any(RedisScript.class), anyList(), anyString(), anyString(), eq("commit"));
    }

    @Test void failedQuotaConsumptionReleasesReservation() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        var call = quotaCall();
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        when(call.proceed()).thenThrow(new IllegalStateException("No credits"));
        assertThatThrownBy(() -> coordinator(redis).coordinate(call)).hasMessage("No credits");
        verify(redis, atLeastOnce()).execute(any(RedisScript.class), anyList(), anyString(), anyString(), eq("rollback"));
        verify(redis, never()).execute(any(RedisScript.class), anyList(), anyString(), anyString(), eq("commit"));
    }

    @Test void compatibilityOverloadsWithoutKeysReserveDistinctOperations() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        var call = quotaCall();
        when(call.getArgs()).thenReturn(new Object[]{1L, 8L, null, "actor"});
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        var coordinator = coordinator(redis);
        coordinator.coordinate(call);
        coordinator.coordinate(call);
        var keys = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(redis, times(2)).execute(any(RedisScript.class), keys.capture(), anyString(), anyString());
        assertThat(keys.getAllValues().get(0)).isNotEqualTo(keys.getAllValues().get(1));
        verify(call, times(2)).proceed();
    }

    @Test void springProxyCoordinatesInheritedCompatibilityOverloads() {
        var redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        var target = mock(com.hyrrapp.modules.jobs.service.JobEntitlementService.class, CALLS_REAL_METHODS);
        var factory = new org.springframework.aop.aspectj.annotation.AspectJProxyFactory(target);
        factory.setInterfaces(com.hyrrapp.modules.jobs.service.JobEntitlementService.class);
        factory.addAspect(coordinator(redis));
        var proxy = (com.hyrrapp.modules.jobs.service.JobEntitlementService) factory.getProxy();
        proxy.enforceAndReserveActiveSlot(1L, 8L, 42L, "actor");
        proxy.enforceAndConsumePostingCredit(1L, 8L, 42L, "actor", "request-1");
        verify(redis, times(2)).execute(any(RedisScript.class), anyList(), anyString(), anyString());
        verify(redis, times(2)).execute(any(RedisScript.class), anyList(), anyString(), anyString(), eq("commit"));
    }

    private ProceedingJoinPoint quotaCall() {
        var call = mock(ProceedingJoinPoint.class);
        var signature = mock(Signature.class);
        when(call.getSignature()).thenReturn(signature);
        when(signature.getName()).thenReturn("enforceAndConsumePostingCredit");
        when(call.getArgs()).thenReturn(new Object[]{1L, 8L, "actor", 42L, "request-1", "PUBLISH"});
        return call;
    }

    private JobQuotaRedisCoordinator coordinator(StringRedisTemplate redis) {
        var transactions = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) { }
            @Override protected void doCommit(DefaultTransactionStatus status) { }
            @Override protected void doRollback(DefaultTransactionStatus status) { }
        };
        var coordinator = new JobQuotaRedisCoordinator(Optional.of(redis), transactions);
        ReflectionTestUtils.setField(coordinator, "enabled", true);
        return coordinator;
    }
}
