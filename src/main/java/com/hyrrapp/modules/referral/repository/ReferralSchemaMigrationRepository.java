package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralSchemaMigrationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralSchemaMigrationRepository extends JpaRepository<ReferralSchemaMigrationEntity, Long> {

    Optional<ReferralSchemaMigrationEntity> findByVersionRank(Integer versionRank);

    Optional<ReferralSchemaMigrationEntity> findByVersionScript(String versionScript);

    List<ReferralSchemaMigrationEntity> findAllByOrderByVersionRankAsc();

    long countBySuccess(Boolean success);
}

