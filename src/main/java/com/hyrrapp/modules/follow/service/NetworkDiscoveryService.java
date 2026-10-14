package com.hyrrapp.modules.follow.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse;
import org.springframework.data.domain.Pageable;

public interface NetworkDiscoveryService {

    /**
     * Recommends eligible, unfollowed people based on verified skills, industry, and professional signals.
     */
    PageResponse<NetworkRecommendationResponse> recommendPeople(
            UserPrincipal viewerPrincipal,
            String query,
            String skill,
            String industry,
            Pageable pageable);

    /**
     * Recommends eligible, unfollowed companies based on industry, active hiring, and professional alignment.
     */
    PageResponse<NetworkRecommendationResponse> recommendCompanies(
            UserPrincipal viewerPrincipal,
            String query,
            String industry,
            Pageable pageable);
}
