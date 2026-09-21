package com.hyrrapp.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSessionDto {
    private String id;
    private String device;
    private String ip;
    private String location;
    private String lastActive;
    private String lastActiveIso;
    private boolean current;
    private String status;
}
