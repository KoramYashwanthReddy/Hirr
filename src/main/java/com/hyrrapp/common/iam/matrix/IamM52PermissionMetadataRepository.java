package com.hyrrapp.common.iam.matrix;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IamM52PermissionMetadataRepository extends JpaRepository<IamM52PermissionMetadataEntity, Long> {
    Optional<IamM52PermissionMetadataEntity> findByPermissionKey(String permissionKey);
}
