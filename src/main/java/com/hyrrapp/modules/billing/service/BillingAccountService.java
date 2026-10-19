package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.BillingAccountStatus;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;

import java.util.List;

public interface BillingAccountService {

    BillingAccountDto getOrCreateIndividualAccount(Long userId, String actorEmail);

    BillingAccountDto getOrCreateCompanyAccount(Long companyId, String actorEmail);

    BillingAccountDto getBillingAccountById(Long accountId);

    BillingAccountDto getBillingAccountByNumber(String accountNumber);

    BillingAccountDto getBillingAccountForUser(Long userId);

    BillingAccountDto getBillingAccountForCompany(Long companyId);

    BillingAccountDto updateBillingContact(Long accountId, UpdateBillingContactRequest request, String actorEmail);

    List<BillingAccountDto> getAllBillingAccounts(BillingAccountType type, BillingAccountStatus status, String search);

    List<BillingMemberDto> getBillingMembers(Long accountId);

    List<SubscriptionEntity> getSubscriptionsForAccount(Long accountId);

    List<InvoiceEntity> getInvoicesForAccount(Long accountId);

    ReconciliationReportDto reconcileLegacyOwnership(String actorEmail);
}
