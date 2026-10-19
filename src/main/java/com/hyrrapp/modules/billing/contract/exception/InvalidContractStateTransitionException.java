package com.hyrrapp.modules.billing.contract.exception;

import com.hyrrapp.modules.billing.contract.domain.ContractStatus;

public class InvalidContractStateTransitionException extends RuntimeException {
    public InvalidContractStateTransitionException(ContractStatus from, ContractStatus to) {
        super("Invalid contract state transition from " + from + " to " + to);
    }

    public InvalidContractStateTransitionException(String message) {
        super(message);
    }
}
