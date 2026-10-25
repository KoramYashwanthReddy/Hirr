package com.hyrrapp.common.versioning;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Metadata record for a governed API endpoint in the HirrApp deprecation and lifecycle registry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiEndpointMetadata {

    private String method;

    private String path;

    @Builder.Default
    private String version = "v1";

    @Builder.Default
    private ApiLifecycleState state = ApiLifecycleState.ACTIVE;

    private String since;

    private String sunset;

    private String successor;

    @Builder.Default
    private String docUrl = "https://hyrrapp.com/docs/api-governance/migration";

    @Builder.Default
    private String domain = "platform";

    @Builder.Default
    private Instant registeredAt = Instant.now();

    @Builder.Default
    private final AtomicLong invocationsCount = new AtomicLong(0);

    public long incrementInvocations() {
        return invocationsCount.incrementAndGet();
    }

    public long getInvocations() {
        return invocationsCount.get();
    }

    public boolean isDeprecated() {
        return state == ApiLifecycleState.DEPRECATED || state == ApiLifecycleState.SUNSET_SCHEDULED;
    }

    public boolean isRetired() {
        return state == ApiLifecycleState.RETIRED || state == ApiLifecycleState.EMERGENCY_DISABLED;
    }
}
