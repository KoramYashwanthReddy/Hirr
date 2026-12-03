package com.hyrrapp.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderConfigurationTest {

    private final PasswordEncoder passwordEncoder = SecurityConfig.createPasswordEncoder();

    @Test
    void newPasswordsUseArgon2idAndCanBeVerified() {
        String encoded = passwordEncoder.encode("correct horse battery staple");

        assertThat(encoded).startsWith("{argon2}");
        assertThat(passwordEncoder.matches("correct horse battery staple", encoded)).isTrue();
        assertThat(passwordEncoder.matches("wrong password", encoded)).isFalse();
        assertThat(passwordEncoder.upgradeEncoding(encoded)).isFalse();
    }

    @Test
    void legacyBcryptPasswordsVerifyAndAreMarkedForRehash() {
        String encoded = "{bcrypt}" + new BCryptPasswordEncoder(10).encode("legacy password");

        assertThat(passwordEncoder.matches("legacy password", encoded)).isTrue();
        assertThat(passwordEncoder.upgradeEncoding(encoded)).isTrue();

        String upgraded = passwordEncoder.encode("legacy password");
        assertThat(upgraded).startsWith("{argon2}");
        assertThat(passwordEncoder.matches("legacy password", upgraded)).isTrue();
    }

    @Test
    void unprefixedLegacyBcryptPasswordsVerifyAndAreMarkedForRehash() {
        String encoded = new BCryptPasswordEncoder(10).encode("legacy password");

        assertThat(passwordEncoder.matches("legacy password", encoded)).isTrue();
        assertThat(passwordEncoder.upgradeEncoding(encoded)).isTrue();
    }
}
