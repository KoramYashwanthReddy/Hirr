package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FeatureFlagRepositoryTest {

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
        featureFlagRepository.deleteAll();
    }

    @Test
    @DisplayName("Repository - Persists Feature Flag successfully")
    void testPersistAndFind() {
        FeatureFlag flag = FeatureFlag.builder()
                .name("Vector Search Beta")
                .flagKey("VECTOR_SEARCH_BETA")
                .description("Controls vector semantic search")
                .category("Search")
                .owner("Search Team")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .build();

        FeatureFlag saved = featureFlagRepository.save(flag);
        entityManager.flush();
        entityManager.clear();

        Optional<FeatureFlag> found = featureFlagRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getFlagKey()).isEqualTo("VECTOR_SEARCH_BETA");
        assertThat(found.get().getStatus()).isEqualTo(FeatureFlagStatus.DISABLED);
        assertThat(found.get().getCreatedAt()).isNotNull();
        assertThat(found.get().getVersion()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Repository - Enforces Unique Key Constraint")
    void testUniqueKeyConstraint() {
        FeatureFlag flag1 = FeatureFlag.builder()
                .name("Flag 1")
                .flagKey("UNIQUE_FLAG_KEY")
                .category("General")
                .build();
        featureFlagRepository.save(flag1);
        entityManager.flush();

        FeatureFlag flag2 = FeatureFlag.builder()
                .name("Flag 2")
                .flagKey("UNIQUE_FLAG_KEY")
                .category("General")
                .build();

        assertThatThrownBy(() -> {
            featureFlagRepository.save(flag2);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Repository - Query Methods and Counts")
    void testCountsAndCustomQueries() {
        FeatureFlag f1 = FeatureFlag.builder().name("F1").flagKey("KEY_1").category("CatA").enabled(true).status(FeatureFlagStatus.ACTIVE).build();
        FeatureFlag f2 = FeatureFlag.builder().name("F2").flagKey("KEY_2").category("CatA").enabled(false).status(FeatureFlagStatus.DISABLED).build();
        FeatureFlag f3 = FeatureFlag.builder().name("F3").flagKey("KEY_3").category("CatB").enabled(false).status(FeatureFlagStatus.ARCHIVED).build();

        featureFlagRepository.save(f1);
        featureFlagRepository.save(f2);
        featureFlagRepository.save(f3);
        entityManager.flush();

        assertThat(featureFlagRepository.existsByFlagKey("KEY_1")).isTrue();
        assertThat(featureFlagRepository.existsByFlagKey("NON_EXISTENT")).isFalse();
        assertThat(featureFlagRepository.findByFlagKey("KEY_2")).isPresent();

        assertThat(featureFlagRepository.countByEnabled(true)).isEqualTo(1);
        assertThat(featureFlagRepository.countByEnabled(false)).isEqualTo(2);
        assertThat(featureFlagRepository.countByStatus(FeatureFlagStatus.ARCHIVED)).isEqualTo(1);
        assertThat(featureFlagRepository.countByStatus(FeatureFlagStatus.DISABLED)).isEqualTo(1);
        assertThat(featureFlagRepository.countByStatus(FeatureFlagStatus.ACTIVE)).isEqualTo(1);
    }

    @Test
    @DisplayName("Repository - Specification Search, Filtering and Pagination")
    void testSpecificationFiltering() {
        FeatureFlag f1 = FeatureFlag.builder().name("Alpha Search").flagKey("ALPHA_SEARCH").category("AI").enabled(true).status(FeatureFlagStatus.ACTIVE).build();
        FeatureFlag f2 = FeatureFlag.builder().name("Beta Matching").flagKey("BETA_MATCH").category("AI").enabled(false).status(FeatureFlagStatus.DISABLED).build();
        FeatureFlag f3 = FeatureFlag.builder().name("Gamma Billing").flagKey("GAMMA_BILLING").category("Billing").enabled(true).status(FeatureFlagStatus.ACTIVE).build();

        featureFlagRepository.save(f1);
        featureFlagRepository.save(f2);
        featureFlagRepository.save(f3);
        entityManager.flush();

        // Search by keyword "search"
        Specification<FeatureFlag> searchSpec = (root, query, cb) ->
                cb.like(cb.lower(root.get("name")), "%search%");
        Page<FeatureFlag> searchResult = featureFlagRepository.findAll(searchSpec, PageRequest.of(0, 10, Sort.by("id")));
        assertThat(searchResult.getContent()).hasSize(1);
        assertThat(searchResult.getContent().get(0).getFlagKey()).isEqualTo("ALPHA_SEARCH");

        // Filter by category "AI"
        Specification<FeatureFlag> categorySpec = (root, query, cb) ->
                cb.equal(root.get("category"), "AI");
        Page<FeatureFlag> categoryResult = featureFlagRepository.findAll(categorySpec, PageRequest.of(0, 10, Sort.by("id")));
        assertThat(categoryResult.getContent()).hasSize(2);
    }
}
