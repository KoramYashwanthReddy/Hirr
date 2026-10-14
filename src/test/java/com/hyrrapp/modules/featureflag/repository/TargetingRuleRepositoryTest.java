package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TargetingRuleRepositoryTest {

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private EntityManager entityManager;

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
                .name("Job Recommendations")
                .flagKey("JOB_RECOMMENDATIONS")
                .category("AI")
                .enabled(true)
                .build());

        env = environmentRepository.save(Environment.builder()
                .name("Targeting Test Env")
                .key("targeting_test_env")
                .status(EnvironmentStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("Repository - Persists targeting rule and retrieves ordered by priority ASC")
    void testPersistAndFindOrderedByPriority() {
        FeatureFlagTargetingRule rule1 = FeatureFlagTargetingRule.builder()
                .featureFlag(flag)
                .environment(env)
                .name("Low priority rule")
                .subjectType(TargetingSubjectType.ALL_ELIGIBLE_USERS)
                .effect(TargetingEffect.INCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .priority(200)
                .build();

        FeatureFlagTargetingRule rule2 = FeatureFlagTargetingRule.builder()
                .featureFlag(flag)
                .environment(env)
                .name("High priority rule")
                .subjectType(TargetingSubjectType.ROLE)
                .subjectReference("ADMIN")
                .effect(TargetingEffect.INCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .priority(50)
                .build();

        ruleRepository.save(rule1);
        ruleRepository.save(rule2);

        entityManager.flush();
        entityManager.clear();

        List<FeatureFlagTargetingRule> rules = ruleRepository
                .findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                        "JOB_RECOMMENDATIONS", "targeting_test_env", TargetingRuleStatus.ACTIVE
                );

        assertThat(rules).hasSize(2);
        assertThat(rules.get(0).getName()).isEqualTo("High priority rule");
        assertThat(rules.get(1).getName()).isEqualTo("Low priority rule");
    }
}
