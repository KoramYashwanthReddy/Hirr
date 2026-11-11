package com.hyrrapp.modules.referral.superadmin.killswitch.repository;

import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralEmergencyControlAuditRepository extends JpaRepository<ReferralEmergencyControlAuditEntity, Long> {

    Page<ReferralEmergencyControlAuditEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<ReferralEmergencyControlAuditEntity> findTop50ByOrderByCreatedAtDesc();

    List<ReferralEmergencyControlAuditEntity> findByControlIdOrderByCreatedAtDesc(Long controlId);
}

