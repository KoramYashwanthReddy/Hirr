package com.hyrrapp.common.observability.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLogLevelRequest {

    @NotBlank(message = "Logger name must not be blank")
    private String loggerName;

    @NotBlank(message = "Log level must not be blank")
    @Pattern(regexp = "^(TRACE|DEBUG|INFO|WARN|ERROR|OFF)$", message = "Invalid log level; must be TRACE, DEBUG, INFO, WARN, ERROR, or OFF")
    private String level;

    private String reason;
}

