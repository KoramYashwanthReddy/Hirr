package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelPreferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OmnichannelPreferenceRepository extends JpaRepository<OmnichannelPreferenceEntity, Long> {
    Optional<OmnichannelPreferenceEntity> findByUserIdAndCompanyId(Long userId, String companyId);
    Optional<OmnichannelPreferenceEntity> findByUserEmailIgnoreCaseAndCompanyId(String userEmail, String companyId);
}

