-- Prevent concurrent workers or repeated customer actions from recording two
-- recovery attempts for the same durable recovery-case sequence number.
CREATE UNIQUE INDEX IF NOT EXISTS uk_recovery_attempt_case_number
    ON billing_payment_recovery_attempts (recovery_case_id, attempt_number);
