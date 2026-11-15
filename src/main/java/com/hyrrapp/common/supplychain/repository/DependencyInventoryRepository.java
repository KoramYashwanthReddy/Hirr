package com.hyrrapp.common.supplychain.repository;

import com.hyrrapp.common.supplychain.entity.DependencyInventoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DependencyInventoryRepository extends JpaRepository<DependencyInventoryEntity, Long> {
    Optional<DependencyInventoryEntity> findByComponentPurl(String componentPurl);
    List<DependencyInventoryEntity> findByEcosystem(String ecosystem);
    List<DependencyInventoryEntity> findByScope(String scope);
    List<DependencyInventoryEntity> findByEcosystemAndScope(String ecosystem, String scope);
}

