-- =========================================================================
-- HIRRAPP MODULE 15: PERSONAL PROFILE VISIBILITY, SECTION-LEVEL PRIVACY AND CONTACT PRIVACY
-- MIGRATION: V62_6
-- =========================================================================

-- 1. Create user_profile_privacies table for granular visibility, section-level privacy and contact protection
CREATE TABLE IF NOT EXISTS user_profile_privacies (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    visibility_mode VARCHAR(30) NOT NULL DEFAULT 'PUBLIC',
    show_contact_info BOOLEAN NOT NULL DEFAULT FALSE,
    show_email BOOLEAN NOT NULL DEFAULT FALSE,
    show_phone BOOLEAN NOT NULL DEFAULT FALSE,
    show_address BOOLEAN NOT NULL DEFAULT FALSE,
    show_birthday BOOLEAN NOT NULL DEFAULT FALSE,
    show_instant_messaging BOOLEAN NOT NULL DEFAULT FALSE,
    show_headline BOOLEAN NOT NULL DEFAULT TRUE,
    show_summary BOOLEAN NOT NULL DEFAULT TRUE,
    show_experience BOOLEAN NOT NULL DEFAULT TRUE,
    show_education BOOLEAN NOT NULL DEFAULT TRUE,
    show_skills BOOLEAN NOT NULL DEFAULT TRUE,
    show_projects BOOLEAN NOT NULL DEFAULT TRUE,
    show_certifications BOOLEAN NOT NULL DEFAULT TRUE,
    show_honors BOOLEAN NOT NULL DEFAULT TRUE,
    show_publications BOOLEAN NOT NULL DEFAULT TRUE,
    show_patents BOOLEAN NOT NULL DEFAULT TRUE,
    show_courses BOOLEAN NOT NULL DEFAULT TRUE,
    show_volunteer BOOLEAN NOT NULL DEFAULT TRUE,
    show_test_scores BOOLEAN NOT NULL DEFAULT TRUE,
    show_organizations BOOLEAN NOT NULL DEFAULT TRUE,
    show_causes BOOLEAN NOT NULL DEFAULT TRUE,
    show_career_breaks BOOLEAN NOT NULL DEFAULT TRUE,
    show_job_preferences BOOLEAN NOT NULL DEFAULT FALSE,
    show_resumes BOOLEAN NOT NULL DEFAULT FALSE,
    show_network BOOLEAN NOT NULL DEFAULT TRUE,
    recruiter_signal BOOLEAN NOT NULL DEFAULT TRUE,
    share_updates BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_profile_privacies_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 2. Indexes for fast visibility filtering and foreign key lookup
CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_user_id ON user_profile_privacies (user_id);
CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_mode ON user_profile_privacies (visibility_mode);

-- 3. Populate existing users with deterministic defaults derived from user_profiles
INSERT INTO user_profile_privacies (user_id, visibility_mode, recruiter_signal, share_updates)
SELECT u.id,
       CASE WHEN p.public_visibility = FALSE THEN 'PRIVATE' ELSE 'PUBLIC' END,
       COALESCE(p.recruiter_signal, TRUE),
       COALESCE(p.share_updates, TRUE)
FROM users u
LEFT JOIN user_profiles p ON p.user_id = u.id
ON CONFLICT (user_id) DO NOTHING;
