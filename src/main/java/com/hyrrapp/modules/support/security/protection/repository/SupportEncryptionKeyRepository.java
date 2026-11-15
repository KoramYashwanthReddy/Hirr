package com.hyrrapp.modules.support.security.protection.repository;

import com.hyrrapp.modules.support.security.protection.entity.SupportEncryptionKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportEncryptionKeyRepository extends JpaRepository<SupportEncryptionKeyEntity, Long> {

    Optional<SupportEncryptionKeyEntity> findByKeyIdentifier(String keyIdentifier);

    List<SupportEncryptionKeyEntity> findByStatus(String status);

    List<SupportEncryptionKeyEntity> findByPurpose(String purpose);

    List<SupportEncryptionKeyEntity> findByPurposeAndStatus(String purpose, String status);

    Optional<SupportEncryptionKeyEntity> findFirstByPurposeAndStatusOrderByActivatedAtDesc(String purpose, String status);
}

