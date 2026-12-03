package com.hyrrapp.common.policy.enforcement;

import com.hyrrapp.common.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Fail-closed domain exception for Module 40 distributed policy enforcement,
 * adapter compatibility, release integrity, and governance transition violations.
 */
@Getter
public class PolicyEnforcementException extends RuntimeException {
    private final ErrorCode errorCode;
    private final HttpStatus status;

    public PolicyEnforcementException(ErrorCode errorCode, HttpStatus status, String message) {
        super(message);
        this.errorCode = errorCode != null ? errorCode : ErrorCode.ACCESS_DENIED;
        this.status = status != null ? status : HttpStatus.FORBIDDEN;
    }

    public static PolicyEnforcementException badRequest(ErrorCode code, String message) {
        return new PolicyEnforcementException(code, HttpStatus.BAD_REQUEST, message);
    }

    public static PolicyEnforcementException forbidden(ErrorCode code, String message) {
        return new PolicyEnforcementException(code, HttpStatus.FORBIDDEN, message);
    }

    public static PolicyEnforcementException conflict(ErrorCode code, String message) {
        return new PolicyEnforcementException(code, HttpStatus.CONFLICT, message);
    }

    public static PolicyEnforcementException serviceUnavailable(ErrorCode code, String message) {
        return new PolicyEnforcementException(code, HttpStatus.SERVICE_UNAVAILABLE, message);
    }
}
