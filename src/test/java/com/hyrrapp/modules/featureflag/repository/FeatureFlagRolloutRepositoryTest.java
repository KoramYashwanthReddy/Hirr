package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FeatureFlagRolloutRepositoryTest {

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    private FeatureFlag flag;
    private Environment env;

    @BeforeEach
    void setUp() {
        rolloutRepository.deleteAll();
        ruleRepository.deleteAll();
        configRepository.deleteAll();
        environmentRepository.deleteAll();
        featureFlagRepository.deleteAll();

        flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Smart Match")
                .flagKey("SMART_MATCH")
                .category("SEARCH")
                .enabled(true)
                .build());

        env = environmentRepository.save(Environment.builder()
                .name("Rollout Test Env")
                .key("rollout_test_env")
                .status(EnvironmentStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("Rollout saves successfully and can be queried by Flag, Env, and Status")
    void saveAndQueryRollout() {
        FeatureFlagRollout rollout = FeatureFlagRollout.builder()
                .featureFlag(flag)
                .environment(env)
                .name("Smart Match 10% Canary")
                .rolloutPercentage(10)
                .rolloutUnit(RolloutUnit.USER)
                .assignmentSalt("unique-salt-999")
                .status(RolloutStatus.ACTIVE)
                .build();

        FeatureFlagRollout saved = rolloutRepository.save(rollout);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();

        Optional<FeatureFlagRollout> found = rolloutRepository.findByFeatureFlagIdAndEnvironmentIdAndStatus(
                flag.getId(), env.getId(), RolloutStatus.ACTIVE
        );

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Smart Match 10% Canary");
        assertThat(found.get().getRolloutPercentage()).isEqualTo(10);
    }

    @Test
    @DisplayName("Query active rollout by Flag Key and Environment Key")
    void findByFlagKeyAndEnvKeyAndStatus() {
        FeatureFlagRollout rollout = FeatureFlagRollout.builder()
                .featureFlag(flag)
                .environment(env)
                .name("Company 50% Rollout")
                .rolloutPercentage(50)
                .rolloutUnit(RolloutUnit.COMPANY)
                .assignmentSalt("comp-salt-1")
                .status(RolloutStatus.ACTIVE)
                .build();

        rolloutRepository.save(rollout);

        Optional<FeatureFlagRollout> found = rolloutRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatus(
                "SMART_MATCH", "rollout_test_env", RolloutStatus.ACTIVE
        );

        assertThat(found).isPresent();
        assertThat(found.get().getRolloutUnit()).isEqualTo(RolloutUnit.COMPANY);
        assertThat(found.get().getRolloutPercentage()).isEqualTo(50);
    }
}
