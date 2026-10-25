package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload contract for "user.registered" (EVT-USR-001).
 * Note: PII is strictly restricted to essential identity pointers; never includes credentials or password hashes.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserRegisteredPayload {
    private Long userId;
    private String email;
    private String role;
    private Instant registeredAt;
    private Long companyId;
}
