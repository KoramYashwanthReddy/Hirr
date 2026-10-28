package com.hyrrapp.modules.hiringmanager.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionAuditDto {

    private Long id;
    private Long requisitionId;
    private String requisitionNumber;
    private Long companyId;
    private String action;
    private String previousStatus;
    private String newStatus;
    private Long actorId;
    private String actorName;
    private String actorEmail;
    private String actorRole;
    private String notes;
    private LocalDateTime timestamp;
}
