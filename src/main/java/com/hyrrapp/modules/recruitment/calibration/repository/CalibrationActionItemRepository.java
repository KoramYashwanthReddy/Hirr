package com.hyrrapp.modules.recruitment.calibration.repository;

import com.hyrrapp.modules.recruitment.calibration.entity.CalibrationActionItem;
import com.hyrrapp.modules.recruitment.calibration.enums.ActionItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalibrationActionItemRepository extends JpaRepository<CalibrationActionItem, Long> {

    List<CalibrationActionItem> findByWorkspaceIdOrderByCreatedAtAsc(Long workspaceId);

    Optional<CalibrationActionItem> findByIdAndCompanyId(Long id, Long companyId);

    long countByWorkspaceIdAndStatus(Long workspaceId, ActionItemStatus status);

    List<CalibrationActionItem> findByWorkspaceIdAndStatus(Long workspaceId, ActionItemStatus status);
}
