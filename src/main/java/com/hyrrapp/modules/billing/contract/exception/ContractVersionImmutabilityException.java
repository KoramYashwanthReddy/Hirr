package com.hyrrapp.modules.billing.contract.exception;

public class ContractVersionImmutabilityException extends RuntimeException {
    public ContractVersionImmutabilityException(String message) {
        super(message);
    }
}
