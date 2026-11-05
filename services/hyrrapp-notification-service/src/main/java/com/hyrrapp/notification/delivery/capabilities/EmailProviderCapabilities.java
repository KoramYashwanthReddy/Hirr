package com.hyrrapp.notification.delivery.capabilities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Module 44: Explicit Capability Declarations for Email Delivery Providers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailProviderCapabilities {

    @Builder.Default
    private boolean htmlSupported = true;

    @Builder.Default
    private boolean plainTextSupported = true;

    @Builder.Default
    private boolean customHeadersSupported = true;

    @Builder.Default
    private boolean attachmentsSupported = false;

    @Builder.Default
    private boolean idempotencySupported = false;

    @Builder.Default
    private boolean deliveryStatusWebhooksSupported = false;

    @Builder.Default
    private boolean bouncesAndComplaintsSupported = false;

    @Builder.Default
    private boolean providerSchedulingSupported = false;

    @Builder.Default
    private int rateLimitPerMinute = 120;
}

