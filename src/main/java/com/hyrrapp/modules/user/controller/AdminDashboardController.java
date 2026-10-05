package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.user.dto.AdminDashboardStatsResponse;
import com.hyrrapp.modules.user.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hyrrapp.modules.superadmin.dto.UserGrowthTrendDto;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/admin/dashboard", "/api/app/admin/dashboard", "/api/admin/analytics", "/api/app/admin/analytics"})
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping({"/stats", "/overview"})
    public ResponseEntity<ApiResponse<AdminDashboardStatsResponse>> getDashboardStats(
            @RequestParam(required = false, defaultValue = "6m") String range) {
        AdminDashboardStatsResponse stats = adminDashboardService.getDashboardStats(range);
        return ResponseEntity.ok(ApiResponse.success("Admin dashboard stats retrieved successfully", stats));
    }

    @GetMapping({"/user-growth", "/analytics/user-growth"})
    public ResponseEntity<ApiResponse<List<UserGrowthTrendDto>>> getUserGrowthTrend(
            @RequestParam(required = false, defaultValue = "6m") String range) {
        AdminDashboardStatsResponse stats = adminDashboardService.getDashboardStats(range);
        return ResponseEntity.ok(ApiResponse.success("User growth trend retrieved successfully", stats.getUserGrowthTrend()));
    }

    @GetMapping({"/role-distribution", "/analytics/role-distribution"})
    public ResponseEntity<ApiResponse<Map<String, Long>>> getRoleDistribution() {
        AdminDashboardStatsResponse stats = adminDashboardService.getDashboardStats("6m");
        return ResponseEntity.ok(ApiResponse.success("Role distribution retrieved successfully", stats.getRoleDistribution()));
    }
}
