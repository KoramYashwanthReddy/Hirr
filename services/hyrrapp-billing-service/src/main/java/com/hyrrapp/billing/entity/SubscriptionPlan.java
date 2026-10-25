package com.hyrrapp.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "billing_plans")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlan {

    @Id
    @Column(name = "plan_code", length = 32, nullable = false)
    private String planCode; // FREE, PREMIUM, PRO

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "price_inr", nullable = false)
    private int priceInr; // Invariant: Free=1, Premium=5, Pro=15

    @Column(name = "billing_cycle", nullable = false)
    private String billingCycle;

    @Column(name = "job_posting_limit", nullable = false)
    private int jobPostingLimit;

    @Column(name = "featured_allowed", nullable = false)
    private boolean featuredAllowed;

    @Column(name = "ai_matching_allowed", nullable = false)
    private boolean aiMatchingAllowed;
}
