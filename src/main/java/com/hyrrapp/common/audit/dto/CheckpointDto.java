package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditIntegrityCheckpointEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckpointDto {
    private String checkpointId;
    private String partitionKey;
    private Long highestSequence;
    private String integrityHash;
    private String verificationStatus;
    private String algorithmVersion;
    private String checkpointType;
    private String createdBy;
    private String notes;
    private Instant checkpointTimestamp;

    public static CheckpointDto fromEntity(AuditIntegrityCheckpointEntity entity) {
        if (entity == null) return null;
        return CheckpointDto.builder()
                .checkpointId(entity.getCheckpointId())
                .partitionKey(entity.getPartitionKey())
                .highestSequence(entity.getHighestSequence())
                .integrityHash(entity.getIntegrityHash())
                .verificationStatus(entity.getVerificationStatus())
                .algorithmVersion(entity.getAlgorithmVersion())
                .checkpointType(entity.getCheckpointType())
                .createdBy(entity.getCreatedBy())
                .notes(entity.getNotes())
                .checkpointTimestamp(entity.getCheckpointTimestamp())
                .build();
    }
}

