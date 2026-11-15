package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.PaymentFailureDiagnosisDto;

public interface PaymentFailureDiagnosisService {

    PaymentFailureDiagnosisDto diagnoseFailure(Long transactionId, UserPrincipal principal);
}

