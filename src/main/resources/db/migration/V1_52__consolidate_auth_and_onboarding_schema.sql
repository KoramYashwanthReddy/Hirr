-- Expand first. Legacy tables remain authoritative until all readers and writers move.
ALTER TABLE users ADD COLUMN IF NOT EXISTS profile_data JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE users ADD COLUMN IF NOT EXISTS preferences JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE users ADD COLUMN IF NOT EXISTS onboarding_state JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE users ADD COLUMN IF NOT EXISTS security_profile JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS onboarding_state JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS registration_draft JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS activation_data JSONB NOT NULL DEFAULT '{}'::jsonb;

-- to_jsonb preserves extension columns added to these tables by earlier installations.
UPDATE users u SET profile_data = u.profile_data || jsonb_build_object('profile', to_jsonb(p) - 'id' - 'user_id')
FROM user_profiles p WHERE p.user_id = u.id;
UPDATE users u SET profile_data = u.profile_data || jsonb_build_object('experience', to_jsonb(p) - 'id' - 'user_id')
FROM user_experience_profiles p WHERE p.user_id = u.id;
UPDATE users u SET profile_data = u.profile_data || jsonb_build_object('careerGoals', goals.items)
FROM (SELECT user_id, jsonb_agg(goal ORDER BY goal) AS items FROM user_career_goals GROUP BY user_id) goals
WHERE goals.user_id = u.id;

UPDATE users u SET preferences = u.preferences || jsonb_build_object(
    'job', to_jsonb(p) - 'id' - 'user_id',
    'desiredJobTitles', COALESCE((SELECT jsonb_agg(t.job_title ORDER BY t.job_title) FROM user_preferred_job_titles t WHERE t.job_preference_id = p.id), '[]'::jsonb),
    'workModes', COALESCE((SELECT jsonb_agg(m.work_mode ORDER BY m.work_mode) FROM user_preferred_work_modes m WHERE m.job_preference_id = p.id), '[]'::jsonb),
    'preferredLocations', COALESCE((SELECT jsonb_agg(l.location ORDER BY l.location) FROM user_preferred_locations l WHERE l.job_preference_id = p.id), '[]'::jsonb),
    'employmentTypes', COALESCE((SELECT jsonb_agg(e.employment_type ORDER BY e.employment_type) FROM user_preferred_employment_types e WHERE e.job_preference_id = p.id), '[]'::jsonb))
FROM user_job_preferences p WHERE p.user_id = u.id;

UPDATE users u SET onboarding_state = u.onboarding_state || (to_jsonb(p) - 'id' - 'user_id')
FROM user_onboarding_progress p WHERE p.user_id = u.id;
-- A registration draft can precede company creation, so its lossless landing place is the user.
UPDATE users u SET onboarding_state = u.onboarding_state || jsonb_build_object('registrationDraft', jsonb_build_object(
    'currentStep', d.current_step, 'draft', CASE WHEN d.draft_json IS NULL THEN '{}'::jsonb ELSE d.draft_json::jsonb END,
    'createdAt', d.created_at, 'updatedAt', d.updated_at))
FROM company_registration_drafts d WHERE d.user_id = u.id;

UPDATE companies c SET onboarding_state = c.onboarding_state || (to_jsonb(o) - 'id' - 'company_id')
FROM company_onboardings o WHERE o.company_id = c.id;
-- Copy an owner's draft when the company already exists; retain the user copy as well.
UPDATE companies c SET registration_draft = c.registration_draft || u.onboarding_state->'registrationDraft'
FROM company_members m JOIN users u ON u.id = m.user_id
WHERE m.company_id = c.id AND m.role IN ('OWNER', 'COMPANY_OWNER')
  AND u.onboarding_state ? 'registrationDraft';

-- Keep the public activation ID and invitation binding for existing activation URLs.
-- An activation can precede membership creation. Add a pending member so its JSONB
-- destination exists without granting tenant access or changing members_count.
INSERT INTO company_members (user_id, company_id, role, status, invited_by_user_id, department, access_type, permissions)
SELECT a.user_id, a.company_id, a.target_role, 'PENDING', i.invited_by_user_id,
       i.department, COALESCE(i.access_type, 'FULL'), i.permissions
FROM (SELECT DISTINCT ON (user_id, company_id) * FROM role_activation_profiles
      ORDER BY user_id, company_id, updated_at DESC, id DESC) a
JOIN company_invitations i ON i.id = a.invitation_id
LEFT JOIN company_members m ON m.user_id = a.user_id AND m.company_id = a.company_id
WHERE m.id IS NULL
ON CONFLICT (user_id, company_id) DO NOTHING;

UPDATE company_members m SET activation_data = m.activation_data ||
    (to_jsonb(a) - 'user_id' - 'company_id') || jsonb_build_object('invitationId', a.invitation_id)
FROM (SELECT DISTINCT ON (user_id, company_id) * FROM role_activation_profiles
      ORDER BY user_id, company_id, updated_at DESC, id DESC) a
WHERE a.user_id = m.user_id AND a.company_id = m.company_id;

DO $$
BEGIN
    IF to_regclass('iam_user_security_profiles') IS NOT NULL THEN
        EXECUTE 'UPDATE users u SET security_profile = u.security_profile || (to_jsonb(p) - ''user_id'') FROM iam_user_security_profiles p WHERE p.user_id = u.id';
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (lower(email));
CREATE INDEX IF NOT EXISTS idx_company_members_company_user ON company_members (company_id, user_id);
CREATE INDEX IF NOT EXISTS idx_company_members_activation_id ON company_members ((activation_data->>'id'));
CREATE INDEX IF NOT EXISTS idx_company_members_activation_invitation ON company_members ((activation_data->>'invitationId'));
CREATE INDEX IF NOT EXISTS idx_external_identities_provider_subject ON external_identities (provider, provider_subject);
