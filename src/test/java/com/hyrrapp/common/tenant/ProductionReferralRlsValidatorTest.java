package com.hyrrapp.common.tenant;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductionReferralRlsValidatorTest {

    @Test
    void rejectsBypassingDatabaseRole() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("pg_roles"), org.mockito.ArgumentMatchers.eq(Boolean.class)))
                .thenReturn(false);
        var validator = new ProductionReferralRlsValidator(new MockEnvironment().withProperty("APP_ENV", "prod"), jdbc);
        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NOBYPASSRLS");
    }

    @Test
    void rejectsMissingForcedRlsAndAcceptsCompleteSetup() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("pg_roles"), org.mockito.ArgumentMatchers.eq(Boolean.class)))
                .thenReturn(true);
        when(jdbc.queryForObject(contains("c.relforcerowsecurity"), org.mockito.ArgumentMatchers.eq(Integer.class)))
                .thenReturn(1, 2);
        when(jdbc.queryForObject(contains("pg_policy"), org.mockito.ArgumentMatchers.eq(Integer.class)))
                .thenReturn(4);
        var validator = new ProductionReferralRlsValidator(new MockEnvironment().withProperty("APP_ENV", "prod"), jdbc);
        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("forced row-level security");
        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void skipsProductionChecksInDevelopment() {
        var validator = new ProductionReferralRlsValidator(new MockEnvironment(), mock(JdbcTemplate.class));
        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }
}
