package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportItemDto {

    private Long id;
    private String name;
    private String type;
    private String category;
    private String format;
    private String generatedBy;
    private String date;
    private String status;
    private Long fileSizeKb;
    private String integrityHash;
}
