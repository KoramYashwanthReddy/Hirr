package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldDifferenceDto {
    private String fieldPath;
    private String differenceType; // ADDED, REMOVED, MODIFIED
    private Object oldValue;
    private Object newValue;
    private boolean sensitive;
}

