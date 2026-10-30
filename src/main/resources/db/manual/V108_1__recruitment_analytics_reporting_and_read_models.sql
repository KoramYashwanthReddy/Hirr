-- V108_1: Recruitment Analytics, Reporting & Read-Model Optimization
-- Module 35: Enterprise recruitment read models, aggregated pipeline metrics, and daily projection tables

CREATE TABLE IF NOT EXISTS recruitment_analytics_daily_metrics (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    metric_date DATE NOT NULL,
    applications_received INT NOT NULL DEFAULT 0,
    screenings_completed INT NOT NULL DEFAULT 0,
    interviews_scheduled INT NOT NULL DEFAULT 0,
    interviews_completed INT NOT NULL DEFAULT 0,
    interviews_cancelled INT NOT NULL DEFAULT 0,
    offers_generated INT NOT NULL DEFAULT 0,
    offers_delivered INT NOT NULL DEFAULT 0,
    offers_accepted INT NOT NULL DEFAULT 0,
    offers_rejected INT NOT NULL DEFAULT 0,
    offers_expired INT NOT NULL DEFAULT 0,
    hires_confirmed INT NOT NULL DEFAULT 0,
    rejections_issued INT NOT NULL DEFAULT 0,
    withdrawals_recorded INT NOT NULL DEFAULT 0,
    avg_time_to_interview_hours NUMERIC(10,2) DEFAULT 0.00,
    avg_time_to_offer_hours NUMERIC(10,2) DEFAULT 0.00,
    avg_time_to_hire_hours NUMERIC(10,2) DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recruitment_daily_company_date UNIQUE (company_id, metric_date)
);

CREATE INDEX IF NOT EXISTS idx_recruitment_daily_company_date 
    ON recruitment_analytics_daily_metrics(company_id, metric_date);

CREATE INDEX IF NOT EXISTS idx_recruitment_daily_date 
    ON recruitment_analytics_daily_metrics(metric_date);

