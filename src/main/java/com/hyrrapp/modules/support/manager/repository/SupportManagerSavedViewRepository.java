package com.hyrrapp.modules.support.manager.repository;

import com.hyrrapp.modules.support.manager.entity.SupportManagerSavedViewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportManagerSavedViewRepository extends JpaRepository<SupportManagerSavedViewEntity, Long> {

    Optional<SupportManagerSavedViewEntity> findByViewId(String viewId);

    List<SupportManagerSavedViewEntity> findByManagerUserIdOrderByCreatedAtDesc(Long managerUserId);

    Optional<SupportManagerSavedViewEntity> findByManagerUserIdAndIsDefaultTrue(Long managerUserId);
}

