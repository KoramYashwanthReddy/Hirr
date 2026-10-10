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
}
