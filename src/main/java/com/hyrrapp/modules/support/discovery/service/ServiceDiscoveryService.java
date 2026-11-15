package com.hyrrapp.modules.support.discovery.service;

import com.hyrrapp.modules.support.discovery.dto.*;

import java.util.List;
import java.util.Optional;

public interface ServiceDiscoveryService {
    ServiceDiscoverySummaryDto getSummary();
    List<ServiceDiscoveryNodeDto> getAllServices();
    Optional<ServiceDiscoveryNodeDto> getServiceById(String id);
    List<ServiceCommunicationEdgeDto> getAllRelationships();
    Optional<String> resolveEndpoint(String serviceId);
    List<CommunicationDiagnosticDto> getDiagnostics();
    DiscoveryValidationReportDto validateDiscoveryGovernance();
}

