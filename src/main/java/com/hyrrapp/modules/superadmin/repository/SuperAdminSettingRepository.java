package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SuperAdminSettingRepository extends JpaRepository<PlatformSetting, Long> {
    Optional<PlatformSetting> findByKey(String key);
}
