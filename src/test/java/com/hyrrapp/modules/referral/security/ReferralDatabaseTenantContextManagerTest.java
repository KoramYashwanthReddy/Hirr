package com.hyrrapp.modules.referral.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class ReferralDatabaseTenantContextManagerTest {

    @Test
    void rejectsPostgresBindingOutsideTransaction() {
        ReferralDatabaseTenantContextManager manager = postgresManager(mock(JdbcTemplate.class));
        assertThatThrownBy(() -> manager.bindDatabaseTenantContext(10L, 20L, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active transaction");
    }

    @Test
    void rejectsFailedPostgresBinding() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT set_config(?, ?, true)"), eq(String.class),
                anyString(), anyString())).thenThrow(new IllegalStateException("database rejected setting"));
        ReferralDatabaseTenantContextManager manager = postgresManager(jdbc);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThatThrownBy(() -> manager.bindDatabaseTenantContext(10L, 20L, false))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("binding failed");
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @SuppressWarnings("unchecked")
    private ReferralDatabaseTenantContextManager postgresManager(JdbcTemplate jdbc) {
        ObjectProvider<DataSource> dataSource = mock(ObjectProvider.class);
        ObjectProvider<JdbcTemplate> jdbcProvider = mock(ObjectProvider.class);
        when(jdbcProvider.getIfAvailable()).thenReturn(jdbc);
        ReferralDatabaseTenantContextManager manager = spy(new ReferralDatabaseTenantContextManager(dataSource, jdbcProvider));
        doReturn(true).when(manager).isPostgreSqlConnection();
        return manager;
    }
}
