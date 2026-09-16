package com.hyrrapp.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class InterviewDataInitializer implements CommandLineRunner {

    @Override
    public void run(String... args) {
        log.info("InterviewDataInitializer: hardcoded data seeding is disabled. All interview data is managed dynamically via APIs.");
    }
}
