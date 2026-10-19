-- =========================================================================
-- HIRRAPP MODULE 10: CANONICAL COMPANY PROFILE POSTAL CODE & DATA ARCHITECTURE (V62_3)
-- =========================================================================

-- Ensures the canonical organization entity possesses postal_code and related profile attributes
ALTER TABLE companies ADD COLUMN IF NOT EXISTS postal_code VARCHAR(50);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS logo_url VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS banner_url TEXT;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS tagline VARCHAR(500);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_instagram VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_youtube VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE;

-- Create index on domain and name for efficient lookup
CREATE INDEX IF NOT EXISTS idx_companies_domain ON companies (domain);
CREATE INDEX IF NOT EXISTS idx_companies_status ON companies (status);
