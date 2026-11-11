package com.hyrrapp.modules.referral.event.model;

/**
 * Domain event types participating in the recruitment-referral event processing pipeline.
 */
public enum RecruitmentEventType {
    APPLICATION_SUBMITTED,
    APPLICATION_STATUS_CHANGED,
    RESUME_COMPLETENESS_EVALUATED,
    REFERRAL_APPLICATION_LINKED,
    REFERRAL_LIFECYCLE_TRANSITIONED,
    RECRUITMENT_PROCESSING_FAILED
}

