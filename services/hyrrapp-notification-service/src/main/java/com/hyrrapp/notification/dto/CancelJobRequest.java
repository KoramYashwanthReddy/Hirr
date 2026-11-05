package com.hyrrapp.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Module 24: Request DTO for cancelling a background job.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelJobRequest {

    private String reason;
}

