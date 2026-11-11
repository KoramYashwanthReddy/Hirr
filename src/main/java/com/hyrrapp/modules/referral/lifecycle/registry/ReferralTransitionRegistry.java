package com.hyrrapp.modules.referral.lifecycle.registry;

import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionDefinition;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Centralized registry of valid referral lifecycle transitions and authorization rules.
 */
@Component
public class ReferralTransitionRegistry {

    private final List<ReferralTransitionDefinition> transitions = new ArrayList<>();

    public ReferralTransitionRegistry() {
        registerStandardTransitions();
    }

    private void registerStandardTransitions() {
        // TR_SUBMIT: DRAFT -> SUBMITTED
        register(ReferralTransitionDefinition.builder()
                .transitionId(ReferralTransitionId.TR_SUBMIT)
                .fromState(ReferralLifecycleState.DRAFT)
                .toState(ReferralLifecycleState.SUBMITTED)
                .allowedRoles(Set.of("ROLE_REFERRER", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                .requiresReason(false)
                .terminal(false)
                .description("Submit draft referral for active processing")
                .build());

        // TR_REQUEST_CANDIDATE_ACTION: SUBMITTED -> PENDING_CANDIDATE_ACTION
        register(ReferralTransitionDefinition.builder()
                .transitionId(ReferralTransitionId.TR_REQUEST_CANDIDATE_ACTION)
                .fromState(ReferralLifecycleState.SUBMITTED)
                .toState(ReferralLifecycleState.PENDING_CANDIDATE_ACTION)
                .allowedRoles(Set.of("ROLE_REFERRER", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                .requiresReason(false)
                .terminal(false)
                .description("Request candidate profile update or consent action")
                .build());

        // TR_CANDIDATE_ACCEPT: SUBMITTED / PENDING_CANDIDATE_ACTION -> CANDIDATE_ACCEPTED
        for (ReferralLifecycleState from : List.of(ReferralLifecycleState.SUBMITTED, ReferralLifecycleState.PENDING_CANDIDATE_ACTION)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                    .fromState(from)
                    .toState(ReferralLifecycleState.CANDIDATE_ACCEPTED)
                    .allowedRoles(Set.of("ROLE_CANDIDATE", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                    .requiresReason(false)
                    .terminal(false)
                    .description("Candidate accepts the referral invitation")
                    .build());
        }

        // TR_EVALUATE_ELIGIBILITY: SUBMITTED / CANDIDATE_ACCEPTED -> ELIGIBILITY_PENDING
        for (ReferralLifecycleState from : List.of(ReferralLifecycleState.SUBMITTED, ReferralLifecycleState.CANDIDATE_ACCEPTED)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_EVALUATE_ELIGIBILITY)
                    .fromState(from)
                    .toState(ReferralLifecycleState.ELIGIBILITY_PENDING)
                    .allowedRoles(Set.of("ROLE_CANDIDATE", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(false)
                    .terminal(false)
                    .description("Initiate resume completeness validation")
                    .build());
        }

        // TR_MARK_ELIGIBLE: SUBMITTED / CANDIDATE_ACCEPTED / ELIGIBILITY_PENDING / REQUIRES_REVIEW -> ELIGIBLE
        for (ReferralLifecycleState from : List.of(
                ReferralLifecycleState.SUBMITTED,
                ReferralLifecycleState.CANDIDATE_ACCEPTED,
                ReferralLifecycleState.ELIGIBILITY_PENDING,
                ReferralLifecycleState.REQUIRES_REVIEW)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_MARK_ELIGIBLE)
                    .fromState(from)
                    .toState(ReferralLifecycleState.ELIGIBLE)
                    .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(false)
                    .terminal(false)
                    .description("Resume verified as complete and eligible for bounty")
                    .build());
        }

        // TR_LINK_APPLICATION: SUBMITTED / CANDIDATE_ACCEPTED / ELIGIBLE / REQUIRES_REVIEW -> APPLICATION_LINKED
        for (ReferralLifecycleState from : List.of(
                ReferralLifecycleState.SUBMITTED,
                ReferralLifecycleState.CANDIDATE_ACCEPTED,
                ReferralLifecycleState.ELIGIBLE,
                ReferralLifecycleState.REQUIRES_REVIEW)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_LINK_APPLICATION)
                    .fromState(from)
                    .toState(ReferralLifecycleState.APPLICATION_LINKED)
                    .allowedRoles(Set.of("ROLE_CANDIDATE", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(false)
                    .terminal(false)
                    .description("Link referral to active recruitment job application")
                    .build());
        }

        // TR_START_RECRUITMENT: ELIGIBLE / APPLICATION_LINKED / REQUIRES_REVIEW -> IN_RECRUITMENT
        for (ReferralLifecycleState from : List.of(
                ReferralLifecycleState.ELIGIBLE,
                ReferralLifecycleState.APPLICATION_LINKED,
                ReferralLifecycleState.REQUIRES_REVIEW)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_START_RECRUITMENT)
                    .fromState(from)
                    .toState(ReferralLifecycleState.IN_RECRUITMENT)
                    .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(false)
                    .terminal(false)
                    .description("Move candidate into active interview and evaluation pipeline")
                    .build());
        }

        // TR_COMPLETE: APPLICATION_LINKED / IN_RECRUITMENT -> COMPLETED (Terminal)
        for (ReferralLifecycleState from : List.of(ReferralLifecycleState.APPLICATION_LINKED, ReferralLifecycleState.IN_RECRUITMENT)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_COMPLETE)
                    .fromState(from)
                    .toState(ReferralLifecycleState.COMPLETED)
                    .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(true)
                    .terminal(true)
                    .description("Candidate successfully hired and referral milestone completed")
                    .build());
        }

        // TR_DISQUALIFY: from all non-terminal states -> DISQUALIFIED (Terminal)
        for (ReferralLifecycleState from : ReferralLifecycleState.values()) {
            if (!from.isTerminal()) {
                register(ReferralTransitionDefinition.builder()
                        .transitionId(ReferralTransitionId.TR_DISQUALIFY)
                        .fromState(from)
                        .toState(ReferralLifecycleState.DISQUALIFIED)
                        .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                        .requiresReason(true)
                        .terminal(true)
                        .description("Disqualify referral due to policy, completeness failure, or fraud")
                        .build());
            }
        }

        // TR_FLAG_FOR_REVIEW: from all non-terminal states -> REQUIRES_REVIEW
        for (ReferralLifecycleState from : ReferralLifecycleState.values()) {
            if (!from.isTerminal() && from != ReferralLifecycleState.REQUIRES_REVIEW) {
                register(ReferralTransitionDefinition.builder()
                        .transitionId(ReferralTransitionId.TR_FLAG_FOR_REVIEW)
                        .fromState(from)
                        .toState(ReferralLifecycleState.REQUIRES_REVIEW)
                        .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN", "ROLE_SYSTEM"))
                        .requiresReason(true)
                        .terminal(false)
                        .description("Flag referral for recruiter or fraud review")
                        .build());
            }
        }

        // TR_CLEAR_REVIEW: from REQUIRES_REVIEW -> SUBMITTED, ELIGIBLE, APPLICATION_LINKED, IN_RECRUITMENT
        for (ReferralLifecycleState to : List.of(
                ReferralLifecycleState.SUBMITTED,
                ReferralLifecycleState.ELIGIBLE,
                ReferralLifecycleState.APPLICATION_LINKED,
                ReferralLifecycleState.IN_RECRUITMENT)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_CLEAR_REVIEW)
                    .fromState(ReferralLifecycleState.REQUIRES_REVIEW)
                    .toState(to)
                    .allowedRoles(Set.of("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                    .requiresReason(true)
                    .terminal(false)
                    .description("Clear review hold and restore referral progression")
                    .build());
        }

        // TR_CANCEL: from all non-terminal states -> CANCELLED (Terminal)
        for (ReferralLifecycleState from : ReferralLifecycleState.values()) {
            if (!from.isTerminal()) {
                register(ReferralTransitionDefinition.builder()
                        .transitionId(ReferralTransitionId.TR_CANCEL)
                        .fromState(from)
                        .toState(ReferralLifecycleState.CANCELLED)
                        .allowedRoles(Set.of("ROLE_CANDIDATE", "ROLE_REFERRER", "ROLE_RECRUITER", "ROLE_COMPANY_ADMIN", "ROLE_ADMIN"))
                        .requiresReason(true)
                        .terminal(true)
                        .description("Cancel referral request")
                        .build());
            }
        }

        // TR_EXPIRE: SUBMITTED / PENDING_CANDIDATE_ACTION / ELIGIBLE -> EXPIRED (Terminal)
        for (ReferralLifecycleState from : List.of(
                ReferralLifecycleState.SUBMITTED,
                ReferralLifecycleState.PENDING_CANDIDATE_ACTION,
                ReferralLifecycleState.ELIGIBLE)) {
            register(ReferralTransitionDefinition.builder()
                    .transitionId(ReferralTransitionId.TR_EXPIRE)
                    .fromState(from)
                    .toState(ReferralLifecycleState.EXPIRED)
                    .allowedRoles(Set.of("ROLE_ADMIN", "ROLE_SYSTEM"))
                    .requiresReason(false)
                    .terminal(true)
                    .description("Validity window expired without required milestone")
                    .build());
        }
    }

    private void register(ReferralTransitionDefinition def) {
        this.transitions.add(def);
    }

    public List<ReferralTransitionDefinition> getAllTransitions() {
        return Collections.unmodifiableList(transitions);
    }

    public List<ReferralTransitionDefinition> findDefinitionsByFromState(ReferralLifecycleState fromState) {
        return transitions.stream()
                .filter(t -> t.getFromState() == fromState)
                .toList();
    }

    public Optional<ReferralTransitionDefinition> findDefinition(
            ReferralLifecycleState fromState,
            ReferralTransitionId transitionId,
            ReferralLifecycleState toState
    ) {
        return transitions.stream()
                .filter(t -> t.getFromState() == fromState && t.getTransitionId() == transitionId)
                .filter(t -> toState == null || t.getToState() == toState)
                .findFirst();
    }

    public Optional<ReferralTransitionDefinition> findDefinition(
            ReferralLifecycleState fromState,
            ReferralTransitionId transitionId
    ) {
        return findDefinition(fromState, transitionId, null);
    }

    public boolean isTransitionPermitted(ReferralLifecycleState fromState, ReferralTransitionId transitionId) {
        return transitions.stream()
                .anyMatch(t -> t.getFromState() == fromState && t.getTransitionId() == transitionId);
    }
}

