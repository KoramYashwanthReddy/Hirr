package com.hyrrapp.modules.billing.contract.exception;

public class ContractNotFoundException extends RuntimeException {
    public ContractNotFoundException(Long id) {
        super("Enterprise contract not found with id: " + id);
    }

    public ContractNotFoundException(String message) {
        super(message);
    }
}
