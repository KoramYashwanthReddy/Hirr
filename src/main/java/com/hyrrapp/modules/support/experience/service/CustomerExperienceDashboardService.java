package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.support.experience.dto.CustomerExperienceDashboardDto;

import java.time.LocalDateTime;

public interface CustomerExperienceDashboardService {
    CustomerExperienceDashboardDto getDashboard(String companyId, String period, LocalDateTime customStart, LocalDateTime customEnd);
}

