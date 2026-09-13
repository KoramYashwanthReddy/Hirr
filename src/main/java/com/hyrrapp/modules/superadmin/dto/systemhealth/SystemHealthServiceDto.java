package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthServiceDto {
    private String id;
    private String name;
    private String desc;
    private String status;
    private String responseTime;
    private String uptime;
    private String category;
    private String iconSvg;
}
