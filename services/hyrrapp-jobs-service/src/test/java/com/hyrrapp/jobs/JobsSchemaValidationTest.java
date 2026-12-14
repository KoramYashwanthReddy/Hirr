package com.hyrrapp.jobs;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = JobsServiceApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:jobs_schema_validate;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=always"
})
@ActiveProfiles("test")
class JobsSchemaValidationTest {

    @Test
    void cleanInstallSchemaMatchesEntities() {
        // Startup performs SQL initialization followed by Hibernate validation.
    }
}
