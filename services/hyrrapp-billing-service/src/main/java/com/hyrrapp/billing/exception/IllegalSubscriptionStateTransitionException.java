package com.hyrrapp.billing.exception;

import com.hyrrapp.billing.entity.CompanySubscription;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class IllegalSubscriptionStateTransitionException extends RuntimeException {

    public IllegalSubscriptionStateTransitionException(CompanySubscription.Status from, CompanySubscription.Status to) {
        super("Illegal subscription state transition from " + from + " to " + to);
    }

    public IllegalSubscriptionStateTransitionException(String message) {
        super(message);
    }
}

