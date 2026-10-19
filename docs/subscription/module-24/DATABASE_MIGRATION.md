# MODULE 24: DATABASE MIGRATION SPECIFICATION

---

### 1. Migration Overview

Database migrations for Module 24 are declared in `src/main/resources/schema.sql` under **Section 64: MODULE 24: TAX CALCULATION & JURISDICTION-AWARE BILLING ENGINE**. In accordance with HirrApp database initialization conventions, all statements are separated by the `^^^` delimiter (`spring.sql.init.separator: ^^^`).

---

### 2. Schema Structure

1. **`billing_tax_jurisdictions`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `jurisdiction_code`: VARCHAR(50) UNIQUE NOT NULL (e.g., `IN-TG`, `IN-INTER`, `US-CA`, `GB`)
   - `country_code`: VARCHAR(2) NOT NULL
   - `state_region_code`: VARCHAR(20)
   - `name`: VARCHAR(150) NOT NULL
   - `jurisdiction_type`: VARCHAR(50) (`NATIONAL`, `STATE`, `PROVINCIAL`, `MUNICIPAL`, `SPECIAL_ZONE`)
   - `sourcing_rule`: VARCHAR(50) (`ORIGIN`, `DESTINATION`)
   - `default_currency`: VARCHAR(10) NOT NULL
   - `reverse_charge_supported`: BOOLEAN NOT NULL DEFAULT FALSE
   - `status`: VARCHAR(50) NOT NULL DEFAULT 'ACTIVE'

2. **`billing_tax_categories`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `code`: VARCHAR(50) UNIQUE NOT NULL (e.g., `STANDARD_SERVICES`, `DIGITAL_PRODUCTS`, `CONSULTING_SERVICES`, `EXEMPT_SUPPLIES`, `ZERO_RATED`)
   - `name`: VARCHAR(150) NOT NULL
   - `is_taxable`: BOOLEAN NOT NULL DEFAULT TRUE

3. **`billing_tax_rules`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `rule_identifier`: VARCHAR(100) UNIQUE NOT NULL
   - `jurisdiction_code`: VARCHAR(50) REFERENCES `billing_tax_jurisdictions(jurisdiction_code)`
   - `category_code`: VARCHAR(50) REFERENCES `billing_tax_categories(code)`
   - `version`: INT NOT NULL DEFAULT 1
   - `pricing_mode`: VARCHAR(30) (`TAX_EXCLUSIVE`, `TAX_INCLUSIVE`)
   - `total_tax_rate`: NUMERIC(7, 4) NOT NULL
   - `rounding_mode`: VARCHAR(30) NOT NULL DEFAULT 'HALF_UP'
   - `effective_from`: TIMESTAMP NOT NULL
   - `effective_to`: TIMESTAMP
   - `status`: VARCHAR(30) (`DRAFT`, `PUBLISHED`, `SUSPENDED`, `RETIRED`)
   - `exemption_eligible`: BOOLEAN NOT NULL DEFAULT TRUE
   - `reverse_charge_eligible`: BOOLEAN NOT NULL DEFAULT FALSE
   - `priority`: INT NOT NULL DEFAULT 100

4. **`billing_tax_rule_components`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `rule_id`: BIGINT NOT NULL REFERENCES `billing_tax_rules(id)` ON DELETE CASCADE
   - `component_name`: VARCHAR(100) NOT NULL (e.g., `CGST`, `SGST`, `IGST`, `State Tax`, `Local Tax`)
   - `rate`: NUMERIC(7, 4) NOT NULL
   - `is_compound`: BOOLEAN NOT NULL DEFAULT FALSE
   - `calculation_order`: INT NOT NULL DEFAULT 1

5. **`billing_tax_profiles`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `billing_account_id`: BIGINT UNIQUE NOT NULL REFERENCES `billing_accounts(id)` ON DELETE CASCADE
   - `company_id`: BIGINT REFERENCES `companies(id)` ON DELETE SET NULL
   - `user_id`: BIGINT REFERENCES `users(id)` ON DELETE SET NULL
   - `legal_name`: VARCHAR(200) NOT NULL
   - `country_code`: VARCHAR(2) NOT NULL DEFAULT 'IN'
   - `state_region_code`: VARCHAR(20)
   - `tax_id`: VARCHAR(100)
   - `tax_id_type`: VARCHAR(50) DEFAULT 'STANDARD'
   - `tax_registration_status`: VARCHAR(50) DEFAULT 'UNVERIFIED'
   - `customer_classification`: VARCHAR(50) DEFAULT 'INDIVIDUAL_B2C'
   - `exemption_certificate_number`: VARCHAR(100)
   - `exemption_expires_at`: TIMESTAMP

6. **`billing_tax_calculation_records`**:
   - Immutable audit trail storing calculation provenance, components breakdown JSON, effective rate, taxable base, and totals.
