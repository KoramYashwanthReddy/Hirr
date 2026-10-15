package com.hyrrapp.modules.company.entity;

public enum DuplicateResolutionAction {
    MARK_CONFIRMED_DUPLICATE,
    MARK_FALSE_POSITIVE,
    LINK_TO_EXISTING_CASE,
    REQUEST_EVIDENCE,
    ESCALATE_FOR_INVESTIGATION,
    ALLOW_REVERIFICATION,
    DISMISS
}
