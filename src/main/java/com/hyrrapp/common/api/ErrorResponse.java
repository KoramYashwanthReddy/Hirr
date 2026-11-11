package com.hyrrapp.common.api;

import com.hyrrapp.common.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    @Builder.Default
    private boolean success = false;

    private int status;

    private String error;

    private String code;

    private String message;

    private String path;

    @JsonProperty("fieldErrors")
    private Map<String, String> fieldErrors;

    private String correlationId;

    private String requestId;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    public Map<String, String> getValidationErrors() {
        return fieldErrors;
    }

    public void setValidationErrors(Map<String, String> validationErrors) {
        this.fieldErrors = validationErrors;
    }

    public static ErrorResponse of(int status, String error, String message, String path) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .message(message)
                .path(path)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse of(int status, String error, ErrorCode code, String message, String path) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .code(code != null ? code.name() : null)
                .message(message)
                .path(path)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse of(int status, String error, String code, String message, String path) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .code(code)
                .message(message)
                .path(path)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse ofValidation(int status, String error, String message, String path, Map<String, String> fieldErrors) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .code(ErrorCode.VALIDATION_ERROR.name())
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse ofValidation(int status, String error, ErrorCode code, String message, String path, Map<String, String> fieldErrors) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .code(code != null ? code.name() : ErrorCode.VALIDATION_ERROR.name())
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse ofValidation(int status, String error, String code, String message, String path, Map<String, String> fieldErrors) {
        String cid = com.hyrrapp.config.CorrelationContext.getCorrelationId();
        String rid = com.hyrrapp.config.CorrelationContext.getRequestId();
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .code(code != null ? code : ErrorCode.VALIDATION_ERROR.name())
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .correlationId(!cid.isBlank() ? cid : null)
                .requestId(!rid.isBlank() ? rid : null)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
