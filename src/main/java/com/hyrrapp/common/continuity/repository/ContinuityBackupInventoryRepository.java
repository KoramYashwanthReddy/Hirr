package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityBackupInventoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityBackupInventoryRepository extends JpaRepository<ContinuityBackupInventoryEntity, Long> {

    Optional<ContinuityBackupInventoryEntity> findByInventoryId(String inventoryId);

    List<ContinuityBackupInventoryEntity> findByBackupScopeOrderByInventoryIdAsc(String backupScope);

    List<ContinuityBackupInventoryEntity> findAllByOrderByInventoryIdAsc();
}
