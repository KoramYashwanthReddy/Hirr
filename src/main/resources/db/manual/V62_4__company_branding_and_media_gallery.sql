-- =========================================================================
-- HIRRAPP MODULE 11: COMPANY BRANDING, LOGO, COVER BANNER, MEDIA & SOCIAL LINKS (V62_4)
-- =========================================================================

-- 1. Company Brand Palette and Extended Social Links
ALTER TABLE companies ADD COLUMN IF NOT EXISTS primary_brand_color VARCHAR(20) DEFAULT '#2563EB';
ALTER TABLE companies ADD COLUMN IF NOT EXISTS secondary_brand_color VARCHAR(20) DEFAULT '#0F172A';
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_facebook VARCHAR(255);

-- 2. Company Media Gallery Table
CREATE TABLE IF NOT EXISTS company_media (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    caption VARCHAR(500),
    media_type VARCHAR(50) NOT NULL DEFAULT 'IMAGE',
    storage_reference VARCHAR(500) NOT NULL,
    url VARCHAR(1000) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_media_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_company_media_company_id ON company_media (company_id);
CREATE INDEX IF NOT EXISTS idx_company_media_published ON company_media (company_id, is_published, display_order);
