package com.hyrrapp.modules.integration.communication;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
@Data public class TestMessageRequest { @Pattern(regexp = "^#?[a-zA-Z0-9_-]{1,80}$", message = "Invalid Slack channel") private String channel; }
