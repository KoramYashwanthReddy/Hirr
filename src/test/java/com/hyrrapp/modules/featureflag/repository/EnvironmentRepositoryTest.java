package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagEnvironmentConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EnvironmentRepositoryTest {

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        rolloutRepository.deleteAll();
        ruleRepository.deleteAll();
        configRepository.deleteAll();
        environmentRepository.deleteAll();
        featureFlagRepository.deleteAll();
    }

    @Test
    @DisplayName("Repository - Persists Environment successfully")
    void testPersistAndFind() {
        Environment env = Environment.builder()
                .name("Staging Pre-Prod")
                .key("staging_preprod")
                .description("Pre-production staging environment")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(false)
                .build();

        Environment saved = environmentRepository.save(env);
        entityManager.flush();
        entityManager.clear();

        Optional<Environment> found = environmentRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getKey()).isEqualTo("staging_preprod");
        assertThat(found.get().getStatus()).isEqualTo(EnvironmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("Repository - Enforces unique environment key constraint")
    void testUniqueKeyConstraint() {
        Environment env1 = Environment.builder()
                .name("Development Primary")
                .key("development")
                .status(EnvironmentStatus.ACTIVE)
                .build();
        environmentRepository.save(env1);
        entityManager.flush();

        Environment env2 = Environment.builder()
                .name("Development Secondary")
                .key("development")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        assertThatThrownBy(() -> {
            environmentRepository.save(env2);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Repository - Persists FeatureFlagEnvironmentConfig and enforces (flag, env) uniqueness")
    void testFeatureFlagEnvironmentConfig_Uniqueness() {
        Environment env = environmentRepository.findByKey("production").orElseGet(() ->
                environmentRepository.save(Environment.builder()
                        .name("Production")
                        .key("production")
                        .status(EnvironmentStatus.ACTIVE)
                        .build())
        );

        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Resume AI")
                .flagKey("RESUME_AI")
                .category("AI")
                .build());

        FeatureFlagEnvironmentConfig cfg1 = configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .environment(env)
                .featureFlag(flag)
                .enabled(true)
                .build());

        entityManager.flush();
        entityManager.clear();

        Optional<FeatureFlagEnvironmentConfig> found = configRepository.findById(cfg1.getId());
        assertThat(found).isPresent();
        assertThat(found.get().isEnabled()).isTrue();

        // Attempt duplicate config for same flag and environment
        FeatureFlagEnvironmentConfig cfg2 = FeatureFlagEnvironmentConfig.builder()
                .environment(env)
                .featureFlag(flag)
                .enabled(false)
                .build();

        assertThatThrownBy(() -> {
            configRepository.save(cfg2);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Repository - Cross-environment isolation: Flag can be enabled in dev and disabled in prod")
    void testCrossEnvironmentIsolation() {
        Environment dev = environmentRepository.findByKey("development").orElseGet(() ->
                environmentRepository.save(Environment.builder()
                        .name("Development")
                        .key("development")
                        .status(EnvironmentStatus.ACTIVE)
                        .build())
        );

        Environment prod = environmentRepository.findByKey("production").orElseGet(() ->
                environmentRepository.save(Environment.builder()
                        .name("Production")
                        .key("production")
                        .status(EnvironmentStatus.ACTIVE)
                        .build())
        );

        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Experimental AI")
                .flagKey("EXP_AI")
                .category("AI")
                .build());

        // Enabled in Dev
        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .environment(dev)
                .featureFlag(flag)
                .enabled(true)
                .build());

        // Disabled in Prod
        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .environment(prod)
                .featureFlag(flag)
                .enabled(false)
                .build());

        entityManager.flush();
        entityManager.clear();

        Optional<FeatureFlagEnvironmentConfig> devConfig =
                configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("EXP_AI", "development");
        Optional<FeatureFlagEnvironmentConfig> prodConfig =
                configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("EXP_AI", "production");

        assertThat(devConfig).isPresent();
        assertThat(devConfig.get().isEnabled()).isTrue();

        assertThat(prodConfig).isPresent();
        assertThat(prodConfig.get().isEnabled()).isFalse();
    }
}
