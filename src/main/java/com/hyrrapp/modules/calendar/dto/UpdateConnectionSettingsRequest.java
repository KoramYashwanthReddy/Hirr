package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateConnectionSettingsRequest {

    private Boolean syncEnabled;

    private Boolean inboundSyncEnabled;

    private Integer syncIntervalMinutes;
}
