package com.hyrrapp.modules.support.knowledge.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ContextualKnowledgeDiscoveryService {

    // 1. Centralized Help Center
    HelpCenterLandingDto getHelpCenterLanding(UserPrincipal user);

    // 2. Contextual Knowledge Discovery
    ContextualDiscoveryResponseDto discoverContextualArticles(String contextId, String topic, String categoryId, Integer limit, UserPrincipal user);

    // 3. Role-Specific Discovery
    Page<KnowledgeArticleDto> getRoleRelevantArticles(String requestedRole, Pageable pageable, UserPrincipal user);

    // 4. Safe Search
    Page<KnowledgeArticleDto> searchHelpArticles(String query, String categoryId, Pageable pageable, UserPrincipal user);

    // 5. Context Allowlist
    Set<String> getSupportedContexts();

    // 6. Context Mapping Admin Governance
    List<ContextMappingDto> listContextMappings(String contextId, Boolean activeOnly);

    Optional<ContextMappingDto> getContextMappingById(String mappingId);

    ContextMappingDto createContextMapping(CreateContextMappingRequest request, String actorName);

    ContextMappingDto updateContextMapping(String mappingId, UpdateContextMappingRequest request, String actorName);

    ContextMappingDto updateContextMappingStatus(String mappingId, boolean active, String actorName);

    void deleteContextMapping(String mappingId, String actorName);
}

