package com.hyrrapp.governance.repository;

import com.hyrrapp.governance.model.GovernancePlatformSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GovernancePlatformSettingsRepository extends JpaRepository<GovernancePlatformSettings, Long> {

    default Optional<GovernancePlatformSettings> getGlobalSettings() {
        return findById(1L);
    }
}
