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
public class OAuthUserInfo {
    private OAuthProvider provider;
    private String subject;
    private String email;
    private boolean emailVerified;
    private String name;
    private String firstName;
    private String lastName;
}