package com.hyrrapp.template;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class TemplateServiceApplicationTests {

    @Test
    @DisplayName("Spring ApplicationContext bootstraps cleanly without errors")
    void contextLoads() {
        // Confirms all beans, configurations, and security filters initialize cleanly
    }
}

