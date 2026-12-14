-- V1_52 copied durable auth and onboarding data into the consolidated JSONB columns.
-- Drop dependent preference rows before their parent; avoid CASCADE so unexpected
-- external foreign keys fail the migration instead of being removed implicitly.
DROP TABLE IF EXISTS user_preferred_job_titles;
DROP TABLE IF EXISTS user_preferred_work_modes;
DROP TABLE IF EXISTS user_preferred_locations;
DROP TABLE IF EXISTS user_preferred_employment_types;
DROP TABLE IF EXISTS user_job_preferences;

DROP TABLE IF EXISTS user_career_goals;
DROP TABLE IF EXISTS user_experience_profiles;
DROP TABLE IF EXISTS user_profiles;
DROP TABLE IF EXISTS user_onboarding_progress;

DROP TABLE IF EXISTS company_onboardings;
DROP TABLE IF EXISTS company_registration_drafts;
DROP TABLE IF EXISTS company_registration_email_verifications;
DROP TABLE IF EXISTS role_activation_profiles;

DROP TABLE IF EXISTS iam_user_security_profiles;
DROP TABLE IF EXISTS oauth_states;
DROP TABLE IF EXISTS identity_login_states;
DROP TABLE IF EXISTS auth_password_reset_tokens;
