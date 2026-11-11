package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Lifecycle status of a referral policy version.
 * Published versions are strictly immutable.
 */
@Getter
@RequiredArgsConstructor
public enum PolicyVersionStatus {

    /**
     * Policy is in draft state. Editable by authorized administrators.
     * Cannot be bound to active campaigns until published.
     */
    DRAFT("Draft", "Policy draft in authoring state. Mutable.", true),

    /**
     * Policy is published and active for campaign binding.
     * Strictly immutable; any term modifications require a new version draft.
     */
    PUBLISHED("Published", "Published active policy version. Strictly immutable.", false),

    /**
     * Policy is retired/deprecated.
     * Existing bound campaigns retain historical attribution; new campaigns cannot bind.
     */
    RETIRED("Retired", "Retired policy version. Immutable; unavailable for new campaigns.", false);

    private final String displayName;
    private final String description;
    private final boolean editable;
}

