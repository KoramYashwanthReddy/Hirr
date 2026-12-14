package com.hyrrapp.modules.hiringmanager.document;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequisitionAuditEntry {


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
