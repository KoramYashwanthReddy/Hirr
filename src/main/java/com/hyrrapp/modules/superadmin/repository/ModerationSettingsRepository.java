package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.ModerationSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ModerationSettingsRepository extends JpaRepository<ModerationSettings, Long> {
}
