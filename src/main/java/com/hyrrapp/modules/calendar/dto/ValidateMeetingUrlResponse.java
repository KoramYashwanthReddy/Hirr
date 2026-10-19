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
public class ValidateMeetingUrlResponse {

    private boolean valid;
    private String normalizedUrl;
    private MeetingProvider detectedProvider;
    private String errorMessage;

    public String getError() {
        return errorMessage;
    }

    public void setError(String error) {
        this.errorMessage = error;
    }
}

