package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.PlatformAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformAssetRepository extends JpaRepository<PlatformAsset, Long> {
    Optional<PlatformAsset> findByAssetKey(String assetKey);
}
