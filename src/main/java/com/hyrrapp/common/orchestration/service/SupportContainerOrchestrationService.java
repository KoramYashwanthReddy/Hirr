package com.hyrrapp.common.orchestration.service;

import com.hyrrapp.common.orchestration.dto.*;

import java.util.List;

public interface SupportContainerOrchestrationService {
    OrchestrationCatalogDto getCatalog();
    OrchestrationDashboardSummaryDto getDashboardSummary();

    List<OrchestrationClusterDto> listClusters();
    OrchestrationClusterDto getCluster(String clusterId);

    List<ContainerServiceDto> listServices(String targetEnvironment);
    ContainerServiceDto getService(String serviceId);
    ContainerServiceDto createService(CreateContainerServiceRequest request, String actor);
    ContainerServiceDto updateService(String serviceId, UpdateContainerServiceRequest request, String actor);

    List<NetworkPolicyDto> listNetworkPolicies();
    NetworkPolicyDto getNetworkPolicy(String policyId);
    NetworkPolicyDto createNetworkPolicy(CreateNetworkPolicyRequest request, String actor);
    NetworkPolicyDto updateNetworkPolicy(String policyId, UpdateNetworkPolicyRequest request, String actor);

    List<EnvironmentPromotionDto> listPromotions();
    EnvironmentPromotionDto triggerPromotion(TriggerPromotionRequest request, String actor);
    EnvironmentPromotionDto approvePromotion(String promotionId, ApprovePromotionRequest request, String approver);
    EnvironmentPromotionDto rollbackPromotion(String targetEnvironment, String reason, String actor);
}

