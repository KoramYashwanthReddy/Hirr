package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingSettingRepository extends JpaRepository<BillingSettingEntity, Long> {
    Optional<BillingSettingEntity> findBySettingKey(String settingKey);
    List<BillingSettingEntity> findByCategory(String category);

    @org.springframework.data.jpa.repository.Query("SELECT s FROM BillingSettingEntity s WHERE s.isEncrypted = true AND (s.keyVersion IS NULL OR s.keyVersion != :targetKeyVersion)")
    List<BillingSettingEntity> findSettingsNeedingReencryption(@org.springframework.data.repository.query.Param("targetKeyVersion") String targetKeyVersion, org.springframework.data.domain.Pageable pageable);
}
