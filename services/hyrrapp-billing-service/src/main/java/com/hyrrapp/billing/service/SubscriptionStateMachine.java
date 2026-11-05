package com.hyrrapp.billing.service;

import com.hyrrapp.billing.entity.CompanySubscription.Status;
import com.hyrrapp.billing.exception.IllegalSubscriptionStateTransitionException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Component
public class SubscriptionStateMachine {

    private final Map<Status, Set<Status>> allowedTransitions = new EnumMap<>(Status.class);

    public SubscriptionStateMachine() {
        allowedTransitions.put(Status.PENDING, EnumSet.of(Status.ACTIVE, Status.CANCELLED, Status.EXPIRED));
        allowedTransitions.put(Status.TRIALING, EnumSet.of(Status.ACTIVE, Status.CANCELLED, Status.EXPIRED, Status.PAST_DUE));
        allowedTransitions.put(Status.ACTIVE, EnumSet.of(Status.CANCEL_SCHEDULED, Status.CANCELLED, Status.PAST_DUE, Status.SUSPENDED, Status.EXPIRED));
        allowedTransitions.put(Status.CANCEL_SCHEDULED, EnumSet.of(Status.ACTIVE, Status.CANCELLED, Status.EXPIRED));
        allowedTransitions.put(Status.PAST_DUE, EnumSet.of(Status.ACTIVE, Status.CANCELLED, Status.EXPIRED, Status.SUSPENDED));
        allowedTransitions.put(Status.SUSPENDED, EnumSet.of(Status.ACTIVE, Status.CANCELLED, Status.EXPIRED));
        allowedTransitions.put(Status.CANCELLED, EnumSet.noneOf(Status.class));
        allowedTransitions.put(Status.EXPIRED, EnumSet.noneOf(Status.class));
    }

    public boolean canTransition(Status from, Status to) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to) {
            return true;
        }
        Set<Status> allowed = allowedTransitions.get(from);
        return allowed != null && allowed.contains(to);
    }

    public void validateTransition(Status from, Status to) {
        if (!canTransition(from, to)) {
            throw new IllegalSubscriptionStateTransitionException(from, to);
        }
    }
}

