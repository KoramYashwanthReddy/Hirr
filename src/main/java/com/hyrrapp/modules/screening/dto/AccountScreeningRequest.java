package com.hyrrapp.modules.screening.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountScreeningRequest {

    private Long companyId;
    private Long referralId;
    private String correlationId;
    private String email;

    @Builder.Default
    private Boolean checkModule20Identity = Boolean.TRUE;

    @Builder.Default
    private Boolean checkModule21Duplicates = Boolean.TRUE;
}

