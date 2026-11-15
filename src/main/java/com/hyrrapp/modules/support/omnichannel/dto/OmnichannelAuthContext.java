package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelAuthContext {
    private Long userId;
    private String userEmail;
    private String userName;
    private String userRole;
    private String companyId;
    private boolean authenticated;
    private boolean supportStaff;
    private boolean admin;
    private boolean auditor;
}

