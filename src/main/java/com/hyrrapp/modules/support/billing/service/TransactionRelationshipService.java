package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.TransactionRelationshipsDto;

public interface TransactionRelationshipService {

    TransactionRelationshipsDto getRelationships(Long transactionId, UserPrincipal principal);
}

