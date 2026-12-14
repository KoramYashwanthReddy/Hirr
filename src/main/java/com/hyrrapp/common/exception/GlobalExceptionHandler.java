package com.hyrrapp.common.exception;

import com.hyrrapp.common.api.ErrorResponse;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleServiceUnavailableException(
            ServiceUnavailableException ex, HttpServletRequest request) {
        log.warn("Required service unavailable on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                ErrorCode.SERVICE_UNAVAILABLE,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ErrorResponse> handleRateLimitExceededException(
            RateLimitExceededException ex, HttpServletRequest request) {
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                ErrorCode.RATE_LIMIT_EXCEEDED,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(org.springframework.http.HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationExceptions(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }

        ErrorResponse response = ErrorResponse.ofValidation(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                "Validation failed for one or more fields",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolationException(
            ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String propertyPath = violation.getPropertyPath().toString();
            errors.put(propertyPath, violation.getMessage());
        }

        ErrorResponse response = ErrorResponse.ofValidation(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                "Validation failed for one or more parameters",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getValueResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error ->
                    errors.put(paramName != null ? paramName : "parameter", error.getDefaultMessage())
            );
        });

        ErrorResponse response = ErrorResponse.ofValidation(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                "Request parameter validation failed",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("Malformed HTTP request body: {}", ex.getMessage());

        String message = "Malformed JSON request body";
        ErrorCode code = ErrorCode.MALFORMED_JSON;

        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof InvalidFormatException ife && ife.getTargetType() != null && ife.getTargetType().isEnum()) {
                code = ErrorCode.INVALID_ENUM;
                String enumValues = Arrays.toString(ife.getTargetType().getEnumConstants());
                message = String.format("Invalid value '%s' for enum %s. Allowed values: %s",
                        ife.getValue(), ife.getTargetType().getSimpleName(), enumValues);
                break;
            }
            if (cause.getMessage() != null && cause.getMessage().contains("not one of the values accepted for Enum class")) {
                code = ErrorCode.INVALID_ENUM;
                message = "Invalid enum value in request payload";
                break;
            }
            cause = cause.getCause();
        }

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                code,
                message,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        log.warn("Missing required parameter: {}", ex.getParameterName());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INVALID_PARAMETER,
                String.format("Required request parameter '%s' is missing", ex.getParameterName()),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Parameter type mismatch for {}: {}", ex.getName(), ex.getValue());

        Class<?> requiredType = ex.getRequiredType();
        ErrorCode code = ErrorCode.INVALID_PARAMETER;
        String message;

        if (requiredType != null && requiredType.isEnum()) {
            code = ErrorCode.INVALID_ENUM;
            String allowedValues = Arrays.toString(requiredType.getEnumConstants());
            message = String.format("Invalid value '%s' for parameter '%s'. Allowed values: %s",
                    ex.getValue(), ex.getName(), allowedValues);
        } else {
            String typeName = requiredType != null ? requiredType.getSimpleName() : "unknown";
            message = String.format("Failed to convert parameter '%s' with value '%s' to required type '%s'",
                    ex.getName(), ex.getValue(), typeName);
        }

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                code,
                message,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        String uri = request.getRequestURI();
        String accept = request.getHeader("Accept");
        boolean isHtml = (accept != null && accept.contains(org.springframework.http.MediaType.TEXT_HTML_VALUE))
                || (!uri.startsWith("/api") && !uri.startsWith("/actuator") && !uri.startsWith("/v3/api-docs"));

        if (isHtml) {
            log.warn("HTML resource not found: {}, redirecting to /404", uri);
            response.sendRedirect("/404");
            return null;
        }

        log.warn("Endpoint not found: {}", uri);
        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ErrorCode.RESOURCE_NOT_FOUND,
                "Resource or endpoint not found on path: " + uri,
                uri
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(
            ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Resource not found: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ErrorCode.RESOURCE_NOT_FOUND,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(CalendarScheduleConflictException.class)
    public ResponseEntity<ErrorResponse> handleCalendarScheduleConflictException(
            CalendarScheduleConflictException ex, HttpServletRequest request) {
        log.warn("Calendar schedule conflict: {}", ex.getMessage());
        Map<String, String> errors = new HashMap<>();
        if (ex.getConflictResult() != null && !ex.getConflictResult().getConflicts().isEmpty()) {
            errors.put("conflictCategory", ex.getConflictResult().getConflicts().get(0).getCategory().name());
            errors.put("conflictCount", String.valueOf(ex.getConflictResult().getConflictCount()));
            errors.put("conflictDetail", ex.getConflictResult().getConflicts().get(0).getMessage());
        }
        ErrorResponse response = ErrorResponse.ofValidation(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI(),
                errors
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateResourceException(
            DuplicateResourceException ex, HttpServletRequest request) {
        log.warn("Duplicate resource: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.DUPLICATE_RESOURCE,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler({jakarta.persistence.OptimisticLockException.class, org.springframework.orm.ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<ErrorResponse> handleOptimisticLockException(
            Exception ex, HttpServletRequest request) {
        log.warn("Optimistic concurrency conflict on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONCURRENCY_CONFLICT,
                "The requested resource was modified concurrently by another transaction. Please refresh and retry.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(VerificationDraftConflictException.class)
    public ResponseEntity<ErrorResponse> handleVerificationDraftConflictException(
            VerificationDraftConflictException ex, HttpServletRequest request) {
        log.warn("Draft concurrency conflict on stage {}: {}", ex.getStageKey(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler({IdempotencyConflictException.class, com.hyrrapp.modules.billing.idempotency.IdempotencyConflictException.class})
    public ResponseEntity<ErrorResponse> handleIdempotencyConflictException(
            Exception ex, HttpServletRequest request) {
        log.warn("Idempotency conflict on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.IDEMPOTENCY_CONFLICT,
                ex.getMessage() != null ? ex.getMessage() : "Idempotency key was previously used with a different request payload.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler({IdempotencyInProgressException.class, com.hyrrapp.modules.billing.idempotency.IdempotencyInProgressException.class})
    public ResponseEntity<ErrorResponse> handleIdempotencyInProgressException(
            Exception ex, HttpServletRequest request) {
        log.warn("Idempotent operation in progress on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.IDEMPOTENCY_IN_PROGRESS,
                ex.getMessage() != null ? ex.getMessage() : "A request with this idempotency key is currently being processed. Please retry shortly.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .header("Retry-After", "5")
                .body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.idempotency.IdempotencyReconciliationRequiredException.class)
    public ResponseEntity<ErrorResponse> handleIdempotencyReconciliationRequiredException(
            com.hyrrapp.modules.billing.idempotency.IdempotencyReconciliationRequiredException ex, HttpServletRequest request) {
        log.warn("Idempotent operation requires reconciliation on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.idempotency.StaleWorkerFencingException.class)
    public ResponseEntity<ErrorResponse> handleStaleWorkerFencingException(
            com.hyrrapp.modules.billing.idempotency.StaleWorkerFencingException ex, HttpServletRequest request) {
        log.warn("Stale worker fencing violation on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DuplicateInvestigationTransitionException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateInvestigationTransitionException(
            DuplicateInvestigationTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid duplicate investigation transition on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(InterviewScheduleConflictException.class)
    public ResponseEntity<ErrorResponse> handleInterviewScheduleConflictException(
            InterviewScheduleConflictException ex, HttpServletRequest request) {
        log.warn("Interview schedule conflict: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.SCHEDULE_CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(InvalidApplicationStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidApplicationStatusTransitionException(
            InvalidApplicationStatusTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid application status transition: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INVALID_STATUS_TRANSITION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(InvalidInterviewStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInterviewStatusTransitionException(
            InvalidInterviewStatusTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid interview status transition: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INVALID_STATUS_TRANSITION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.integration.model.InvalidLifecycleTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidLifecycleTransitionException(
            com.hyrrapp.modules.integration.model.InvalidLifecycleTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid integration lifecycle transition: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INVALID_STATUS_TRANSITION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidJobStatusTransitionException(
            com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid job status transition: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INVALID_STATUS_TRANSITION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.integration.model.OwnershipInvariantException.class)
    public ResponseEntity<ErrorResponse> handleOwnershipInvariantException(
            com.hyrrapp.modules.integration.model.OwnershipInvariantException ex, HttpServletRequest request) {
        log.warn("Ownership invariant violation: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.integration.model.OwnershipViolationException.class)
    public ResponseEntity<ErrorResponse> handleOwnershipViolationException(
            com.hyrrapp.modules.integration.model.OwnershipViolationException ex, HttpServletRequest request) {
        log.warn("Ownership boundary violation: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                ErrorCode.ACCESS_DENIED,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(ApplicationNotInInterviewStageException.class)
    public ResponseEntity<ErrorResponse> handleApplicationNotInInterviewStageException(
            ApplicationNotInInterviewStageException ex, HttpServletRequest request) {
        log.warn("Application not in INTERVIEW stage: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException.class)
    public ResponseEntity<ErrorResponse> handlePlanChangeValidationException(
            com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException ex, HttpServletRequest request) {
        log.warn("Plan change validation failure on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.PlanChangePaymentRequiredException.class)
    public ResponseEntity<ErrorResponse> handlePlanChangePaymentRequiredException(
            com.hyrrapp.modules.billing.domain.exception.PlanChangePaymentRequiredException ex, HttpServletRequest request) {
        log.warn("Plan change payment required on {}: amountDue={} {}, message={}",
                request.getRequestURI(), ex.getAmountDue(), ex.getCurrency(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.PAYMENT_REQUIRED.value(),
                HttpStatus.PAYMENT_REQUIRED.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.PendingPlanChangeConflictException.class)
    public ResponseEntity<ErrorResponse> handlePendingPlanChangeConflictException(
            com.hyrrapp.modules.billing.domain.exception.PendingPlanChangeConflictException ex, HttpServletRequest request) {
        log.warn("Pending plan change conflict on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.CouponValidationException.class)
    public ResponseEntity<ErrorResponse> handleCouponValidationException(
            com.hyrrapp.modules.billing.domain.exception.CouponValidationException ex, HttpServletRequest request) {
        log.warn("Coupon validation failure on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.CouponNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCouponNotFoundException(
            com.hyrrapp.modules.billing.domain.exception.CouponNotFoundException ex, HttpServletRequest request) {
        log.warn("Coupon not found on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ErrorCode.RESOURCE_NOT_FOUND,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.CouponRedemptionLimitExceededException.class)
    public ResponseEntity<ErrorResponse> handleCouponRedemptionLimitExceededException(
            com.hyrrapp.modules.billing.domain.exception.CouponRedemptionLimitExceededException ex, HttpServletRequest request) {
        log.warn("Coupon redemption limit exceeded on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException.class)
    public ResponseEntity<ErrorResponse> handleTenantAccessViolationException(
            com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException ex, HttpServletRequest request) {
        log.warn("Tenant access violation on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                ErrorCode.ACCESS_DENIED,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.seat.SeatCapacityExceededException.class)
    public ResponseEntity<ErrorResponse> handleSeatCapacityExceededException(
            com.hyrrapp.modules.billing.seat.SeatCapacityExceededException ex, HttpServletRequest request) {
        log.warn("Seat capacity exceeded on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.seat.DuplicateSeatAllocationException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateSeatAllocationException(
            com.hyrrapp.modules.billing.seat.DuplicateSeatAllocationException ex, HttpServletRequest request) {
        log.warn("Duplicate seat allocation on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.seat.IneligibleSeatMemberException.class)
    public ResponseEntity<ErrorResponse> handleIneligibleSeatMemberException(
            com.hyrrapp.modules.billing.seat.IneligibleSeatMemberException ex, HttpServletRequest request) {
        log.warn("Ineligible seat member on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(
            BusinessException ex, HttpServletRequest request) {
        log.warn("Business rule violation: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getErrorCode() != null ? ex.getErrorCode() : ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequestException(
            BadRequestException ex, HttpServletRequest request) {
        log.warn("Bad request: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BAD_REQUEST,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Illegal argument on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BAD_REQUEST,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(
            IllegalStateException ex, HttpServletRequest request) {
        log.warn("Illegal state conflict on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.CONFLICT,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        log.error("Database data integrity violation on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.DATABASE_ERROR,
                "Database constraint violation occurred. Please check submitted data for unique/foreign-key conflicts.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> handleDisabledException(
            DisabledException ex, HttpServletRequest request) {
        log.warn("Disabled user authentication attempt: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                ErrorCode.UNAUTHORIZED,
                "User account is inactive or disabled",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(
            BadCredentialsException ex, HttpServletRequest request) {
        log.warn("Bad credentials attempt: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                ErrorCode.UNAUTHORIZED,
                "Invalid email or password",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler({UnauthorizedException.class, AuthenticationException.class})
    public ResponseEntity<ErrorResponse> handleAuthenticationException(
            Exception ex, HttpServletRequest request) {
        log.warn("Authentication failed: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                ErrorCode.UNAUTHORIZED,
                ex.getMessage() != null ? ex.getMessage() : "Authentication failed",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(
            AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                ErrorCode.ACCESS_DENIED,
                "Access denied: You do not have permission to access this resource",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("Method not supported on path {}: {}", request.getRequestURI(), ex.getMethod());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.METHOD_NOT_ALLOWED.value(),
                HttpStatus.METHOD_NOT_ALLOWED.getReasonPhrase(),
                ErrorCode.METHOD_NOT_ALLOWED,
                String.format("HTTP method '%s' is not supported for this endpoint", ex.getMethod()),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(response);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        log.warn("Media type not supported on path {}: {}", request.getRequestURI(), ex.getContentType());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase(),
                ErrorCode.UNSUPPORTED_MEDIA_TYPE,
                String.format("Content type '%s' is not supported", ex.getContentType()),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.exception.UsageLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleUsageLimitExceededException(
            com.hyrrapp.modules.billing.exception.UsageLimitExceededException ex, HttpServletRequest request) {
        log.warn("Usage limit exceeded on path {}: {}", request.getRequestURI(), ex.getMessage());

        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("success", false);
        body.put("errorCode", "USAGE_LIMIT_EXCEEDED");
        body.put("message", ex.getMessage());
        body.put("feature", ex.getFeature());
        body.put("currentUsage", ex.getCurrentUsage());
        body.put("configuredLimit", ex.getConfiguredLimit());
        body.put("remainingUsage", ex.getRemainingUsage());
        body.put("upgradeUrl", ex.getUpgradeUrl());
        body.put("timestamp", java.time.LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(body);
    }

    @ExceptionHandler(com.hyrrapp.modules.integration.adapter.core.ProviderNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleProviderNotSupportedException(
            com.hyrrapp.modules.integration.adapter.core.ProviderNotSupportedException ex, HttpServletRequest request) {
        log.warn("Provider adapter not found: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ErrorCode.RESOURCE_NOT_FOUND,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.integration.adapter.core.CapabilityNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleCapabilityNotSupportedException(
            com.hyrrapp.modules.integration.adapter.core.CapabilityNotSupportedException ex, HttpServletRequest request) {
        log.warn("Provider capability not supported: {}", ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.BAD_REQUEST,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.apache.catalina.connector.ClientAbortException.class)
    public void handleClientAbortException(org.apache.catalina.connector.ClientAbortException ex, HttpServletRequest request) {
        log.debug("Client aborted connection on path {}: {}", request.getRequestURI(), ex.getMessage());
    }

    @ExceptionHandler(java.io.IOException.class)
    public ResponseEntity<Void> handleIOException(java.io.IOException ex, HttpServletRequest request) {
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
        if (msg.contains("broken pipe") || msg.contains("connection was aborted") || msg.contains("connection reset") || msg.contains("connection reset by peer")) {
            log.debug("Client connection terminated abruptly on path {}: {}", request.getRequestURI(), ex.getMessage());
            return null;
        }
        log.error("I/O error occurred on path {}: ", request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotWritableException.class)
    public ResponseEntity<String> handleHttpMessageNotWritableException(
            org.springframework.http.converter.HttpMessageNotWritableException ex, HttpServletRequest request) {
        log.warn("Could not write HTTP response on path {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(org.springframework.http.MediaType.TEXT_PLAIN)
                .body("Internal Server Error");
    }

    @ExceptionHandler(com.hyrrapp.modules.billing.payment.PaymentProviderException.class)
    public ResponseEntity<ErrorResponse> handlePaymentProviderException(
            com.hyrrapp.modules.billing.payment.PaymentProviderException ex, HttpServletRequest request) {
        log.warn("Payment provider error on {}: [category={}, provider={}] {}",
                request.getRequestURI(), ex.getCategory(), ex.getProvider(), ex.getMessage());
        HttpStatus status = switch (ex.getCategory()) {
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            case AUTHENTICATION_FAILED -> HttpStatus.UNAUTHORIZED;
            case TIMEOUT, PROVIDER_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case RATE_LIMIT_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case UNSUPPORTED_OPERATION -> HttpStatus.NOT_IMPLEMENTED;
            default -> HttpStatus.BAD_GATEWAY;
        };
        ErrorResponse response = ErrorResponse.of(
                status.value(),
                status.getReasonPhrase(),
                ErrorCode.BUSINESS_RULE_VIOLATION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(status).body(response);
    }

    @ExceptionHandler({
            org.springframework.dao.CannotAcquireLockException.class,
            org.springframework.dao.PessimisticLockingFailureException.class,
            jakarta.persistence.PessimisticLockException.class
    })
    public ResponseEntity<ErrorResponse> handlePessimisticLockingException(
            Exception ex, HttpServletRequest request) {
        log.warn("Pessimistic lock acquisition failure on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ErrorCode.LOCK_ACQUISITION_TIMEOUT,
                "Unable to acquire lock on the requested resource due to concurrent operations. Please retry shortly.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }


    @ExceptionHandler(com.hyrrapp.modules.billing.exception.FeatureNotEntitledException.class)
    public ResponseEntity<ErrorResponse> handleFeatureNotEntitledException(
            com.hyrrapp.modules.billing.exception.FeatureNotEntitledException ex, HttpServletRequest request) {
        log.warn("Feature entitlement denied on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                ErrorCode.ACCESS_DENIED,
                ex.getMessage() != null ? ex.getMessage() : "Feature not entitled under your current subscription plan",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(
            org.springframework.web.server.ResponseStatusException ex, HttpServletRequest request) {
        log.warn("Response status exception on path {}: {} - {}", request.getRequestURI(), ex.getStatusCode(), ex.getReason());
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        ErrorCode errorCode = status == HttpStatus.FORBIDDEN
                ? ErrorCode.ACCESS_DENIED
                : (status == HttpStatus.UNAUTHORIZED ? ErrorCode.UNAUTHORIZED
                : status == HttpStatus.SERVICE_UNAVAILABLE ? ErrorCode.SERVICE_UNAVAILABLE : ErrorCode.BAD_REQUEST);

        ErrorResponse response = ErrorResponse.of(
                status.value(),
                status.getReasonPhrase(),
                errorCode,
                ex.getReason() != null ? ex.getReason() : status.getReasonPhrase(),
                request.getRequestURI()
        );
        return ResponseEntity.status(status).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.referral.exception.ReferralDomainException.class)
    public ResponseEntity<ErrorResponse> handleReferralDomainException(
            com.hyrrapp.modules.referral.exception.ReferralDomainException ex, HttpServletRequest request) {
        HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.BAD_REQUEST;
        String errorCodeStr = ex.getErrorCode() != null ? ex.getErrorCode() : "REFERRAL_DOMAIN_VIOLATION";

        if (status.is5xxServerError()) {
            log.error("Internal referral error on path {}: [{}] {}", request.getRequestURI(), errorCodeStr, ex.getMessage(), ex);
        } else {
            log.warn("Referral domain error on path {}: [{}] {}", request.getRequestURI(), errorCodeStr, ex.getMessage());
        }

        Map<String, String> fieldErrors = new HashMap<>();
        if (ex instanceof com.hyrrapp.modules.referral.exception.ReferralValidationException rve && rve.getFieldErrors() != null) {
            fieldErrors.putAll(rve.getFieldErrors());
        }
        if (ex.getRuleId() != null) {
            fieldErrors.put("ruleId", ex.getRuleId());
        }

        ErrorResponse response;
        if (!fieldErrors.isEmpty()) {
            response = ErrorResponse.ofValidation(
                    status.value(),
                    status.getReasonPhrase(),
                    errorCodeStr,
                    ex.getMessage(),
                    request.getRequestURI(),
                    fieldErrors
            );
        } else {
            response = ErrorResponse.of(
                    status.value(),
                    status.getReasonPhrase(),
                    errorCodeStr,
                    ex.getMessage(),
                    request.getRequestURI()
            );
        }

        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        if (ex instanceof com.hyrrapp.modules.referral.exception.ReferralRateLimitException rle) {
            builder.header("Retry-After", String.valueOf(rle.getRetryAfterSeconds()));
        }
        return builder.body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException.class)
    public ResponseEntity<ErrorResponse> handleIncompatibleCurrency(
            com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException ex, HttpServletRequest request) {
        log.warn("Incompatible currency operation on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.INCOMPATIBLE_CURRENCY,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.referral.currency.exception.ExcessCurrencyPrecisionException.class)
    public ResponseEntity<ErrorResponse> handleExcessCurrencyPrecision(
            com.hyrrapp.modules.referral.currency.exception.ExcessCurrencyPrecisionException ex, HttpServletRequest request) {
        log.warn("Excess currency precision on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.EXCESS_CURRENCY_PRECISION,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.modules.referral.currency.exception.UnsupportedCurrencyException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedCurrency(
            com.hyrrapp.modules.referral.currency.exception.UnsupportedCurrencyException ex, HttpServletRequest request) {
        log.warn("Unsupported currency on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.UNSUPPORTED_CURRENCY,
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.springframework.data.core.PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handlePropertyReferenceException(
            org.springframework.data.core.PropertyReferenceException ex, HttpServletRequest request) {
        log.warn("Invalid sort property [{}] on path {}: {}", ex.getPropertyName(), request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ErrorCode.VALIDATION_ERROR,
                "Invalid sort parameter: property '" + ex.getPropertyName() + "' does not exist.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(com.hyrrapp.common.policy.enforcement.PolicyEnforcementException.class)
    public ResponseEntity<ErrorResponse> handlePolicyEnforcementException(
            com.hyrrapp.common.policy.enforcement.PolicyEnforcementException ex, HttpServletRequest request) {
        log.warn("Policy enforcement denial [{}] on path {}: {}", ex.getErrorCode(), request.getRequestURI(), ex.getMessage());
        ErrorResponse response = ErrorResponse.of(
                ex.getStatus().value(),
                ex.getStatus().getReasonPhrase(),
                ex.getErrorCode(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(ex.getStatus()).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneralException(
            Exception ex, HttpServletRequest request) {
        Throwable cause = ex;
        while (cause != null) {
            String msg = cause.getMessage() != null ? cause.getMessage().toLowerCase() : "";
            if (cause instanceof org.apache.catalina.connector.ClientAbortException
                    || msg.contains("connection was aborted")
                    || msg.contains("broken pipe")
                    || msg.contains("connection reset")) {
                log.debug("Client closed connection during processing on path {}: {}", request.getRequestURI(), cause.getMessage());
                return null;
            }
            cause = cause.getCause();
        }

        log.error("Unhandled exception occurred on path {}: ", request.getRequestURI(), ex);
        ErrorResponse response = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                ErrorCode.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred. Please try again later.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(response);
    }
}
