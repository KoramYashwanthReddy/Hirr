package com.hyrrapp.profile;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the independently buildable and deployable HirrApp Profile Service (Module 28).
 * Manages candidate profiles, work histories, educations, competencies, preferences, and completion calculations.
 */
@SpringBootApplication(scanBasePackages = {"com.hyrrapp.profile", "com.hyrrapp.common"})
@ConfigurationPropertiesScan(basePackages = {"com.hyrrapp.profile", "com.hyrrapp.common"})
public class ProfileServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProfileServiceApplication.class, args);
    }
}
