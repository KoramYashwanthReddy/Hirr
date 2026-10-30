package com.hyrrapp.modules.application.lifecycle;

import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;

import java.util.Map;
import java.util.Set;

/**
 * Authoritative lifecycle engine governing all application state transitions, invariants,
 * business preconditions, role authorizations, concurrency checks, and durable audit recording.
 */
public interface ApplicationLifecycleEngine {

    /**
     * Canonical state transition matrix for the recruitment platform.
     * Terminal states (HIRED, REJECTED, WITHDRAWN) have strictly empty target sets (immutable).
     */
    Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED_TRANSITIONS = Map.of(
            ApplicationStatus.APPLIED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.SCREENING, Set.of(
                    ApplicationStatus.APPLIED,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.SHORTLISTED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.INTERVIEW, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.OFFER, Set.of(
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.HIRED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.HIRED, Set.of(),
            ApplicationStatus.REJECTED, Set.of(),
            ApplicationStatus.WITHDRAWN, Set.of()
    );

    /**
     * Executes an authoritative state transition for a job application.
     *
     * @param command parameters for the transition
     * @return updated application response representation
     */
    JobApplicationResponse executeTransition(ApplicationTransitionCommand command);

    /**
     * Checks if a transition from currentStatus to targetStatus is permitted by the state transition matrix.
     */
    boolean isTransitionAllowed(ApplicationStatus currentStatus, ApplicationStatus targetStatus);

    /**
     * Checks if a transition is valid for a given actor role.
     */
    boolean isTransitionAllowedForRole(ApplicationStatus currentStatus, ApplicationStatus targetStatus, String role);

    /**
     * Returns the allowed next statuses from a given status for the specified role.
     */
    Set<ApplicationStatus> getAllowedNextStatuses(ApplicationStatus currentStatus, String role);

    /**
     * Validates transition preconditions, invariants, and authorization.
     */
    void validateTransition(JobApplication application, ApplicationStatus targetStatus, String reason, User actor, String role);
}

