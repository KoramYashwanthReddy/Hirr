package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfraNodeDto {
    private String hostname;
    private String role;
    private String ip;
    private String status;
    private String cpu;
    private String ram;
    private String uptime;
}
