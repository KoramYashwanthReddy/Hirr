package com.hyrrapp.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class JobApplicationDataInitializer implements CommandLineRunner {

    @Override
    public void run(String... args) {
        log.info("JobApplicationDataInitializer: hardcoded job application data seeding is disabled.");
    }
}
