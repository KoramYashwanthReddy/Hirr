package com.hyrrapp.modules.billing.entity;

/**
 * Lifecycle states of an immutable plan version.
 * Controlled lifecycle: DRAFT -> VALIDATED -> PENDING_APPROVAL -> SCHEDULED -> PUBLISHED -> DEPRECATED -> RETIRED -> ARCHIVED
 */
public enum PlanVersionStatus {
    /**
     * Newly created or cloned version. Editable commercial and presentation terms.
     * Not visible or purchasable on public catalog.
     */
    DRAFT,

    /**
     * Syntactically and semantically validated by the pre-publication engine.
     */
    VALIDATED,

    /**
     * Awaiting 4-eyes approval by authorized supervisor or finance lead.
     */
    PENDING_APPROVAL,

    /**
     * Approved and scheduled for activation at a designated future timestamp.
     */
    SCHEDULED,

    /**
     * Active published version. Commercial terms are immutable.
     * Purchasable by new subscriptions if parent plan is active.
     */
    PUBLISHED,

    /**
     * Replaced by a newer active published version. Grandfathered for existing subscriptions.
     */
    SUPERSEDED,

    /**
     * Soft-deprecated. Hidden from public checkout but active subscriptions continue.
     */
    DEPRECATED,

    /**
     * Retired version. No longer available to new subscriptions.
     * Existing subscribers continue with grandfathered commercial terms.
     */
    RETIRED,

    /**
     * Permanently archived version preserved solely for historical audit.
     */
    ARCHIVED;

    public boolean isEditable() {
        return this == DRAFT || this == VALIDATED;
    }

    public boolean isPurchasable() {
        return this == PUBLISHED;
    }

    public boolean isTerminal() {
        return this == ARCHIVED || this == RETIRED;
    }
}

