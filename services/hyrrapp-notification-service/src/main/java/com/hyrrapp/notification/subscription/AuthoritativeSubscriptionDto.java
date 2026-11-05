package com.hyrrapp.notification.subscription;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * Module 29: Authoritative Subscription Data Transfer Object from Billing Domain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthoritativeSubscriptionDto {

    private Long subscriptionId;
    private Long companyId;
    private String planCode;
    private Integer planVersion;
    private String status;
    private boolean entitled;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime cancelEffectiveAt;
    private Long version;
    private Set<String> entitledFeatures;
    private Map<String, Integer> featureQuotas;
}

