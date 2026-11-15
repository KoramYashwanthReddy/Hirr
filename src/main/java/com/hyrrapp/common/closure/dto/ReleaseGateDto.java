package com.hyrrapp.common.closure.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseGateDto {
    private String gateId;
    private String name;
    private String category;
    private Boolean mandatory;
    private Boolean passed;
    private String evidence;
}

