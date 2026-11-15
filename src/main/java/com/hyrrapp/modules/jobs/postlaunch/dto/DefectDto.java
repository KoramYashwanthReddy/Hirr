package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectPriority;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectDto {

    private Long id;
    private String defectRef;
    private String title;
    private String description;
    private DefectCategory category;
    private DefectSeverity severity;
    private DefectPriority priority;
    private String affectedModule;
    private String environment;
    private String reproductionSteps;
    private String expectedBehavior;
    private String actualBehavior;
    private String evidenceReference;
    private String reporterEmail;
    private String assignedTo;
    private DefectStatus status;
    private String resolutionDetails;
    private String verificationNotes;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime closedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<DefectAuditDto> auditHistory;
}

