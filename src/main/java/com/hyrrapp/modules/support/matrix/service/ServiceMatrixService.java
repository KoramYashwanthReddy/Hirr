package com.hyrrapp.modules.support.matrix.service;

import com.hyrrapp.modules.support.matrix.dto.InteractionContractDto;
import com.hyrrapp.modules.support.matrix.dto.MasterServiceInventoryDto;
import com.hyrrapp.modules.support.matrix.dto.MatrixValidationReportDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceDependencyDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceResponsibilityDto;

import java.util.List;

public interface ServiceMatrixService {

    MasterServiceInventoryDto getMasterInventory();

    List<ServiceResponsibilityDto> listServices(String classification, String status);

    ServiceResponsibilityDto getServiceById(String serviceId);

    List<ServiceDependencyDto> listDependencies(String sourceService, String targetService);

    List<InteractionContractDto> listContracts();

    MatrixValidationReportDto validateMatrix();
}

