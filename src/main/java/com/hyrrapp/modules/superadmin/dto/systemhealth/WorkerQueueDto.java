package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerQueueDto {
    private String name;
    private String dispatcher;
    private String threads;
    private String pending;
    private String execTime;
    private String status;
}
