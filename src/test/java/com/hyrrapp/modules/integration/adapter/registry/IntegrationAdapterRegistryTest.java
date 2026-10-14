package com.hyrrapp.modules.integration.adapter.registry;

import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.impl.IntegrationAdapterRegistryImpl;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class IntegrationAdapterRegistryTest {

    private IntegrationAdapterRegistryImpl registry;
    private IntegrationAdapter mockSlackAdapter;
    private IntegrationAdapter mockGreenhouseAdapter;

    @BeforeEach
    void setUp() {
        mockSlackAdapter = mock(IntegrationAdapter.class);
        when(mockSlackAdapter.getProviderId()).thenReturn("slack");
        AdapterMetadata slackMeta = AdapterMetadata.builder()
                .providerId("slack")
                .name("Slack Workspace")
                .supportedCapabilities(Set.of(IntegrationCapability.TEST_CONNECTION))
                .build();
        when(mockSlackAdapter.getMetadata()).thenReturn(slackMeta);

        mockGreenhouseAdapter = mock(IntegrationAdapter.class);
        when(mockGreenhouseAdapter.getProviderId()).thenReturn("greenhouse-ats");
        AdapterMetadata ghMeta = AdapterMetadata.builder()
                .providerId("greenhouse-ats")
                .name("Greenhouse ATS")
                .supportedCapabilities(Set.of(IntegrationCapability.TEST_CONNECTION))
                .build();
        when(mockGreenhouseAdapter.getMetadata()).thenReturn(ghMeta);

        registry = new IntegrationAdapterRegistryImpl(List.of(mockSlackAdapter, mockGreenhouseAdapter));
    }

    @Test
    @DisplayName("Registry discovers and resolves registered adapters successfully")
    void testDiscoverAndResolveAdapters() {
        assertThat(registry.hasAdapter("slack")).isTrue();
        assertThat(registry.hasAdapter("SLACK")).isTrue(); // case-insensitive
        assertThat(registry.hasAdapter("greenhouse-ats")).isTrue();
        assertThat(registry.hasAdapter("unknown-provider")).isFalse();

        Optional<IntegrationAdapter> adapterOpt = registry.getAdapter("slack");
        assertThat(adapterOpt).isPresent();
        assertThat(adapterOpt.get().getProviderId()).isEqualTo("slack");

        IntegrationAdapter required = registry.getRequiredAdapter("slack");
        assertThat(required).isNotNull();

        assertThat(registry.getAllAdapters()).hasSize(2);
        assertThat(registry.getRegisteredProviderIds()).containsExactlyInAnyOrder("slack", "greenhouse-ats");
    }

    @Test
    @DisplayName("Unknown provider resolution throws ProviderNotSupportedException")
    void testUnknownProviderThrowsException() {
        assertThatThrownBy(() -> registry.getRequiredAdapter("unknown-vendor"))
                .isInstanceOf(ProviderNotSupportedException.class)
                .hasMessageContaining("No runtime executable adapter registered for provider: unknown-vendor");
    }

    @Test
    @DisplayName("Duplicate adapter registration throws IllegalStateException")
    void testDuplicateRegistrationDetected() {
        IntegrationAdapter duplicate = mock(IntegrationAdapter.class);
        when(duplicate.getProviderId()).thenReturn("slack");

        assertThatThrownBy(() -> registry.registerAdapter(duplicate))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate provider adapter registration detected for 'slack'");
    }

    @Test
    @DisplayName("Blank or null provider identifier throws IllegalArgumentException")
    void testBlankProviderIdentifierRejected() {
        IntegrationAdapter invalid = mock(IntegrationAdapter.class);
        when(invalid.getProviderId()).thenReturn("   ");

        assertThatThrownBy(() -> registry.registerAdapter(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
