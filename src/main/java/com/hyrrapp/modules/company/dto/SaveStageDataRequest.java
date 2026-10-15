package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaveStageDataRequest {
    private String stageKey;
    private String stageData;
    private Map<String, Object> dataMap;
    private Long version;
}
