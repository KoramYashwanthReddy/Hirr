package com.hyrrapp.modules.referral.ledger.service;

import com.hyrrapp.modules.referral.ledger.dto.*;

import java.util.List;

public interface ReferralLedgerAccountService {

    // ── Account Management ──
    LedgerAccountDto createAccount(Long companyId, CreateLedgerAccountRequest request, Long actorUserId);

    LedgerAccountDto updateAccount(Long companyId, Long accountId, UpdateLedgerAccountRequest request, Long actorUserId);

    LedgerAccountDto getAccountById(Long companyId, Long accountId);

    LedgerAccountDto getAccountByCode(Long companyId, String accountCode);

    List<LedgerAccountDto> listAccounts(Long companyId);

    List<LedgerAccountTreeNodeDto> getAccountTree(Long companyId);

    void deleteAccount(Long companyId, Long accountId, Long actorUserId);

    // ── Transaction Classification ──
    TransactionClassificationDto createClassification(CreateTransactionClassificationRequest request, Long actorUserId);

    TransactionClassificationDto getClassification(String classificationCode);

    List<TransactionClassificationDto> listClassifications();

    // ── Account Mapping ──
    AccountMappingDto createAccountMapping(Long companyId, CreateAccountMappingRequest request, Long actorUserId);

    AccountMappingDto retireMapping(Long companyId, Long mappingId, Long actorUserId);

    List<AccountMappingDto> listAccountMappings(Long companyId);

    ResolvedAccountMappingDto resolveMapping(Long companyId, String classificationCode, String currency);

    // ── Validation Helpers for Posting Engine ──
    void validateAccountForPosting(Long companyId, String accountCode, String currency);
}

