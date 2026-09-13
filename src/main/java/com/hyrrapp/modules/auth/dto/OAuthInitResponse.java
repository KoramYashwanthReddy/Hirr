package com.hyrrapp.modules.auth.dto;

import com.hyrrapp.modules.auth.entity.OAuthProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthInitResponse {
    private OAuthProvider provider;
    private String authUrl;
    private String state;
}