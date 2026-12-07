-- Supports company-scoped diagnostic lists and parity coverage queries.
CREATE INDEX IF NOT EXISTS idx_iam_decision_comparisons_company_domain_time
    ON iam_decision_comparisons (company_id, domain_id, compared_at DESC, id DESC);

-- Supports company and domain scoped unresolved blocker counts.
CREATE INDEX IF NOT EXISTS idx_iam_enforcement_discrepancies_company_domain_severity_state
    ON iam_enforcement_discrepancies (company_id, domain_id, severity, lifecycle_state);
