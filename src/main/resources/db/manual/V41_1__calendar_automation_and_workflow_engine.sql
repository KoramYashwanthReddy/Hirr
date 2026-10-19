-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 22: CALENDAR AUTOMATION & WORKFLOW ENGINE
-- =========================================================================

-- 1. Extend automation_rules with company_id
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS company_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_auto_rules_company ON automation_rules (company_id, enabled);
CREATE INDEX IF NOT EXISTS idx_auto_rules_module ON automation_rules (module, enabled);

-- 2. Extend automation_executions with company_id
ALTER TABLE automation_executions ADD COLUMN IF NOT EXISTS company_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_auto_exec_company ON automation_executions (company_id, status);
