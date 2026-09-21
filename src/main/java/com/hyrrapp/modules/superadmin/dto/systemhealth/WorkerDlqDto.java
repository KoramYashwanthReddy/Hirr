package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerDlqDto {
    private String jobId;
    private String targetQueue;
    private String reason;
    private String retries;
}
