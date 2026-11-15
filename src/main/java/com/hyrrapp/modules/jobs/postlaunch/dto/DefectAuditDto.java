package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectAuditDto {

    private Long id;
    private DefectStatus fromStatus;
    private DefectStatus toStatus;
    private String changedBy;
    private String actionNote;
    private LocalDateTime createdAt;
}

