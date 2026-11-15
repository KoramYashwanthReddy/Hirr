package com.hyrrapp.common.observability.service;

import com.hyrrapp.common.observability.dto.MonitoredServiceDto;
import com.hyrrapp.common.observability.dto.OperationalDashboardSummaryDto;
import com.hyrrapp.common.observability.dto.OperationalHealthCatalogDto;
import com.hyrrapp.common.observability.dto.RegisterMonitoredServiceRequest;
import com.hyrrapp.common.observability.dto.ServiceHealthProbeResultDto;

import java.util.List;

public interface SupportServiceHealthMonitoringService {

    List<MonitoredServiceDto> getAllMonitoredServices();

    MonitoredServiceDto getMonitoredService(String serviceId);

    MonitoredServiceDto registerService(RegisterMonitoredServiceRequest request);

    ServiceHealthProbeResultDto probeService(String serviceId);

    OperationalDashboardSummaryDto getDashboardSummary();

    OperationalHealthCatalogDto getCatalog();
}

