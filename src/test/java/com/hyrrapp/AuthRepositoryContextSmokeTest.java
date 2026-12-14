package com.hyrrapp;

import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AuthRepositoryContextSmokeTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void registersOneCanonicalUserRepository() {
        assertThat(context.getBeanNamesForType(UserRepository.class)).hasSize(1);
    }
}
