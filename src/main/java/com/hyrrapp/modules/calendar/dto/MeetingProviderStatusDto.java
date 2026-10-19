package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.MeetingProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingProviderStatusDto {
    private MeetingProvider provider;
    private String displayName;
    private boolean connected;
    private boolean configured;
    private String accountEmail;
    private String authorizationUrl;
}
