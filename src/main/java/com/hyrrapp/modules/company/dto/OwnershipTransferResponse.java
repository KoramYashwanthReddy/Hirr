package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OwnershipTransferResponse {
    private Long id;
    private Long companyId;
    private String companyName;
    private String currentOwnerName;
    private String currentOwnerEmail;
    private String proposedOwnerName;
    private String proposedOwnerEmail;
    private String token;
    private OwnershipTransferStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
