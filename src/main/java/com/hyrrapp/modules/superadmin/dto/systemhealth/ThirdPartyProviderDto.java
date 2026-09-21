package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdPartyProviderDto {
    private String name;
    private String type;
    private String latency;
    private String uptime;
    private String quota;
    private String status;
}
