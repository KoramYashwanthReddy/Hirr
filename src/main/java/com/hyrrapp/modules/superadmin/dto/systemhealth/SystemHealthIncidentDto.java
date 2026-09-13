package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthIncidentDto {
    private Long id;
    private String time;
    private String severity;
    private String desc;
    private String service;
    private String status;
}
