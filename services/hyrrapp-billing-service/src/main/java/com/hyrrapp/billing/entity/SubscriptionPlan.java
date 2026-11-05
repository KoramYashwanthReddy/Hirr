package com.hyrrapp.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "billing_plans")
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlan {

    @Id
    @Column(name = "plan_code", length = 32, nullable = false)
    private String planCode; // FREE, PREMIUM, PRO

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "price_inr", nullable = false)
    private int priceInr; // Commercial Pricing Invariant: Free=1, Premium=5, Pro=15

    @Column(name = "billing_cycle", nullable = false)
    private String billingCycle;

    @Column(name = "job_posting_limit", nullable = false)
    private int jobPostingLimit;

    @Column(name = "featured_allowed", nullable = false)
    private boolean featuredAllowed;

    @Column(name = "ai_matching_allowed", nullable = false)
    private boolean aiMatchingAllowed;

    @Builder.Default
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Builder.Default
    @Column(name = "trial_days")
    private Integer trialDays = 0;
}
