package com.hyrrapp.modules.jobs.postlaunch.service;

import com.hyrrapp.modules.jobs.postlaunch.dto.CreateDefectRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.DefectDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.UpdateDefectStatusRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TrustedJobSearchDefectService {

    DefectDto createDefect(CreateDefectRequest request, String reporterEmail);

    DefectDto getDefectByRef(String defectRef);

    Page<DefectDto> getDefects(DefectStatus status, DefectSeverity severity, Pageable pageable);

    DefectDto updateDefectStatus(String defectRef, UpdateDefectStatusRequest request, String actorEmail);
}

