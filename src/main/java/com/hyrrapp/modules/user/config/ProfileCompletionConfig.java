package com.hyrrapp.modules.user.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "hyrrapp.profile.completion-weights")
public class ProfileCompletionConfig {

    private int basicProfile = 15;
    private int careerInformation = 10;
    private int primarySkills = 10;
    private int jobPreferences = 10;
    private int experience = 15;
    private int education = 10;
    private int projects = 10;
    private int resume = 15;
    private int certifications = 5;
    private int professionalLinks = 5;
}
