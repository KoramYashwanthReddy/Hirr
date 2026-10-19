package com.hyrrapp.modules.billing.contract.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractDocumentDto {
    private Long id;
    private Long contractId;
    private String documentName;
    private String documentType;
    private String fileUrl;
    private Long fileSizeBytes;
    private String uploadedByEmail;
    private LocalDateTime createdAt;
}
