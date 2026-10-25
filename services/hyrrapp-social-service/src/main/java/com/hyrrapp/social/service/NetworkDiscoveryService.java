package com.hyrrapp.social.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.dto.NetworkRecommendationResponse;
import com.hyrrapp.social.security.UserPrincipal;
import org.springframework.data.domain.Pageable;

public interface NetworkDiscoveryService {

    PageResponse<NetworkRecommendationResponse> recommendPeople(
            UserPrincipal viewerPrincipal,
            String query,
            String skill,
            String industry,
            Pageable pageable);

    PageResponse<NetworkRecommendationResponse> recommendCompanies(
            UserPrincipal viewerPrincipal,
            String query,
            String industry,
            Pageable pageable);
}
