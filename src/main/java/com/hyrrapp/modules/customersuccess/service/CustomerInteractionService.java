package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateCustomerInteractionRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerInteractionDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CustomerInteractionService {
    CustomerInteractionDto recordInteraction(String relationshipId, CreateCustomerInteractionRequest request, UserPrincipal principal);
    CustomerInteractionDto getInteraction(String interactionId);
    Page<CustomerInteractionDto> getInteractionsForRelationship(String relationshipId, Pageable pageable);
    List<CustomerInteractionDto> getInteractionsForCompany(Long companyId);
}

