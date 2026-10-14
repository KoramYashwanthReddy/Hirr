package com.hyrrapp.modules.integration.oauth.dto;

import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.model.RemoteRevocationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthDisconnectionResponse {

    private Long instanceId;
    private String providerId;
    private ExternalAccountStatus status;
    private RemoteRevocationStatus remoteRevocationStatus;
    private String message;
}
