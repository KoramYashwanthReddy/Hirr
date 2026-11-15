package com.hyrrapp.modules.support.identityresolution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerIdentityLookupDto {
    private Long customerId;
    private String email;
    private String name;
    private String companyId;
    private List<ChannelIdentityDto> linkedIdentities;
    private boolean hasConflict;
}

