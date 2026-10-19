package com.hyrrapp.modules.billing.contract.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitContractRequest {
    private String comments;
}
