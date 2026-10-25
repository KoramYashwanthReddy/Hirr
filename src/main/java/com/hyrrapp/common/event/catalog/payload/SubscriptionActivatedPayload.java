package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload contract for "subscription.activated" (EVT-SUB-001).
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SubscriptionActivatedPayload {
    private String subscriptionId;
    private Long companyId;
    private String planCode;
    private Integer jobSlotLimit;
    private Instant periodStartsAt;
    private Instant periodEndsAt;
    private Instant activatedAt;
}
