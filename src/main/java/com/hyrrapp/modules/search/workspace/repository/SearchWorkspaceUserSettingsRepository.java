package com.hyrrapp.modules.search.workspace.repository;

import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceUserSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SearchWorkspaceUserSettingsRepository extends JpaRepository<SearchWorkspaceUserSettings, Long> {

    Optional<SearchWorkspaceUserSettings> findByUserId(Long userId);
}

