package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.modules.billing.dto.ledger.FinancialLedgerMetricsDto;
import com.hyrrapp.modules.billing.reconciliation.ReconciliationDiscrepancyEntity;
import com.hyrrapp.modules.billing.reconciliation.ReconciliationRepairResultDto;

import java.util.List;

public interface FinancialReconciliationService {

    /**
     * Executes financial discrepancy detection scan across payments, refunds, invoices, and credit balances.
     */
    List<ReconciliationDiscrepancyEntity> scanFinancialDiscrepancies(Long billingAccountId);

    /**
     * Executes deterministic automated repair for eligible financial discrepancies.
     */
    ReconciliationRepairResultDto repairFinancialDiscrepancy(Long discrepancyId, String actor);

    /**
     * Gathers operational metrics for financial ledger and reconciliation dashboard.
     */
    FinancialLedgerMetricsDto getMetrics();
}
