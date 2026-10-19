package com.hyrrapp.modules.billing.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a worker attempts to modify or complete an operation whose lease has lapsed
 * and has been superseded by a higher fencing token. Prevents stale workers from overwriting
 * authoritative database state.
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class StaleWorkerFencingException extends RuntimeException {

    private final Long operationId;
    private final String workerId;
    private final Long attemptedFencingToken;
    private final Long currentFencingToken;

    public StaleWorkerFencingException(Long operationId, String workerId, Long attemptedFencingToken, Long currentFencingToken) {
        super(String.format("Fencing violation on operation %d: worker '%s' token %d is stale (current token: %d). Write rejected.",
                operationId, workerId, attemptedFencingToken, currentFencingToken));
        this.operationId = operationId;
        this.workerId = workerId;
        this.attemptedFencingToken = attemptedFencingToken;
        this.currentFencingToken = currentFencingToken;
    }

    public Long getOperationId() {
        return operationId;
    }

    public String getWorkerId() {
        return workerId;
    }

    public Long getAttemptedFencingToken() {
        return attemptedFencingToken;
    }

    public Long getCurrentFencingToken() {
        return currentFencingToken;
    }
}
