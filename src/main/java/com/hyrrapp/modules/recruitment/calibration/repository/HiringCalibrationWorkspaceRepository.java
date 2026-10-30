package com.hyrrapp.modules.recruitment.calibration.repository;

import com.hyrrapp.modules.recruitment.calibration.entity.HiringCalibrationWorkspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HiringCalibrationWorkspaceRepository extends JpaRepository<HiringCalibrationWorkspace, Long> {

    Optional<HiringCalibrationWorkspace> findByCompanyIdAndApplicationId(Long companyId, Long applicationId);

    Optional<HiringCalibrationWorkspace> findByIdAndCompanyId(Long id, Long companyId);

    List<HiringCalibrationWorkspace> findByCompanyIdAndJobId(Long companyId, Long jobId);
}
