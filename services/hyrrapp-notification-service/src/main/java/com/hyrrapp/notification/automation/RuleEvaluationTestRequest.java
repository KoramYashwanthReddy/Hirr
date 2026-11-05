package com.hyrrapp.notification.automation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleEvaluationTestRequest {

    private String eventType;
    private Map<String, Object> samplePayload;
}

