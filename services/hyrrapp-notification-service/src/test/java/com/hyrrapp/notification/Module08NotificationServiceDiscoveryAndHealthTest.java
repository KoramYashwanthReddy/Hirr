package com.hyrrapp.notification;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.health.NotificationDeliveryHealthIndicator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Module 08: Notification Service Discovery, Connectivity & Health Management Tests")
public class Module08NotificationServiceDiscoveryAndHealthTest {

    @Nested
    @DisplayName("1. Health Indicator & Readiness Probes")
    class HealthIndicatorTests {

        @Test
        @DisplayName("Health indicator reports UP when database connection is valid")
        void testHealthyDatabaseReportsUp() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            Connection mockConnection = mock(Connection.class);
            when(mockConnection.isValid(anyInt())).thenReturn(true);
            when(mockDataSource.getConnection()).thenReturn(mockConnection);

            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(false);

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator indicator =
                    new NotificationDeliveryHealthIndicator(provider, emailProps, retentionProps);

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            Map<String, Object> details = health.getDetails();
            assertThat(details.get("serviceName")).isEqualTo("hyrrapp-notification-service");
            assertThat(details.get("networkIdentity")).isEqualTo("hirrapp-notification");
            assertThat(details.get("canonicalPort")).isEqualTo(8082);
            assertThat(details.get("databaseConnectivity")).isEqualTo("UP");
            assertThat(details.get("emailDeliveryState")).isEqualTo("SIMULATED_SANDBOX");
            assertThat(details.get("providerId")).isEqualTo("LOCAL_SANDBOX_CAPTURE");
            assertThat(details.get("retentionPolicy")).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("Health indicator reports DOWN when database connection fails (Readiness failure)")
        void testFailingDatabaseReportsDown() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            when(mockDataSource.getConnection()).thenThrow(new SQLException("Database connection timed out"));

            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator indicator =
                    new NotificationDeliveryHealthIndicator(provider, emailProps, retentionProps);

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("DOWN");
        }

        @Test
        @DisplayName("Health indicator details strictly redact credentials, passwords, and JDBC URLs")
        void testZeroCredentialLeakageInHealthDetails() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            Connection mockConnection = mock(Connection.class);
            when(mockConnection.isValid(anyInt())).thenReturn(true);
            when(mockDataSource.getConnection()).thenReturn(mockConnection);

            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator indicator =
                    new NotificationDeliveryHealthIndicator(provider, emailProps, retentionProps);

            Health health = indicator.health();
            Map<String, Object> details = health.getDetails();

            for (Map.Entry<String, Object> entry : details.entrySet()) {
                String key = entry.getKey().toLowerCase();
                String val = String.valueOf(entry.getValue()).toLowerCase();

                assertThat(key)
                        .doesNotContain("password")
                        .doesNotContain("secret")
                        .doesNotContain("token")
                        .doesNotContain("key");

                assertThat(val)
                        .doesNotContain("password")
                        .doesNotContain("jdbc:")
                        .doesNotContain("bearer ")
                        .doesNotContain("secret");
            }
        }
    }

    @Nested
    @DisplayName("2. Email Degradability & Operational Modes")
    class EmailDegradabilityTests {

        @Test
        @DisplayName("When email is enabled, health reflects ACTIVE_PROVIDER with configured provider ID")
        void testEmailEnabledHealthDetails() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            Connection mockConnection = mock(Connection.class);
            when(mockConnection.isValid(anyInt())).thenReturn(true);
            when(mockDataSource.getConnection()).thenReturn(mockConnection);

            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(true);
            emailProps.setProviderId("JAKARTA_SMTP");
            emailProps.setRequireTls(true);

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator indicator =
                    new NotificationDeliveryHealthIndicator(provider, emailProps, retentionProps);

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails().get("emailDeliveryState")).isEqualTo("ACTIVE_PROVIDER");
            assertThat(health.getDetails().get("providerId")).isEqualTo("JAKARTA_SMTP");
            assertThat(health.getDetails().get("tlsEnforced")).isEqualTo(true);
        }

        @Test
        @DisplayName("Stateless notification deployment without DataSource reports UP with NOT_REQUIRED")
        void testStatelessDeploymentWithoutDataSource() {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(null);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator indicator =
                    new NotificationDeliveryHealthIndicator(provider, emailProps, retentionProps);

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("NOT_REQUIRED");
        }
    }
}

