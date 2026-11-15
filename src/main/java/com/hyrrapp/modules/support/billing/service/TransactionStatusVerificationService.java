package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.TransactionStatusVerificationDto;

public interface TransactionStatusVerificationService {

    TransactionStatusVerificationDto verifyTransactionStatus(Long transactionId, UserPrincipal principal);
}

