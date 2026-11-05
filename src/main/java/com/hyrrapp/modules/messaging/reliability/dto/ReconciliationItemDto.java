package com.hyrrapp.modules.messaging.reliability.dto;

import com.hyrrapp.modules.messaging.reliability.enums.InconsistencySeverity;
import com.hyrrapp.modules.messaging.reliability.enums.InconsistencyType;
import com.hyrrapp.modules.messaging.reliability.enums.RepairAction;
import com.hyrrapp.modules.messaging.reliability.enums.RepairStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationItemDto {
    private Long id;
    private String runId;
    private String itemRef;
    private InconsistencyType inconsistencyType;
    private InconsistencySeverity severity;
    private String eventId;
    private String eventType;
    private String sourceTable;
    private Long sourceRecordId;
    private String details;
    private RepairAction repairAction;
    private RepairStatus repairStatus;
    private LocalDateTime repairedAt;
    private String repairedBy;
    private LocalDateTime createdAt;
}

