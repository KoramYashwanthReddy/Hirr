package com.hyrrapp.modules.integration.imports.repository;

import com.hyrrapp.modules.integration.imports.entity.ImportItem;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportItemRepository extends JpaRepository<ImportItem, Long> {
    Page<ImportItem> findByRunId(Long runId, Pageable pageable);
}
