# MODULE 24: TAX CALCULATION & JURISDICTION-AWARE BILLING ENGINE
## High-Level Architecture & Domain Specifications

---

### 1. Executive Summary

Module 24 establishes an enterprise-grade, server-authoritative tax calculation engine for HirrApp. In a multi-tenant global SaaS environment, billing transactions must accurately determine and record jurisdictional taxes across individual B2C users, enterprise B2B customers, multi-state domestic transactions, and international exports.

Tax calculation is strictly server-authoritative. The browser or client is never permitted to supply tax rates, tax amounts, jurisdiction overrides, or exemptions as authoritative financial inputs.

---

### 2. Architecture & Domain Boundaries

```mermaid
graph TD
    A[Checkout / Subscription Lifecycle] -->|Quote / Calculate| B(TaxCalculationService)
    C[Invoice Finalization] -->|Authoritative Snapshots| B
    B --> D[TaxJurisdictionResolutionService]
    B --> E[TaxProfileService]
    B --> F[(Tax Rules & Components)]
    D --> G[(billing_tax_jurisdictions)]
    E --> H[(billing_tax_profiles)]
    F --> I[(billing_tax_rules)]
    B --> J[(billing_tax_calculation_records)]
    K[Super Admin Console] -->|Manage Rules / Sim| L(TaxConfigurationService)
    L --> F
    L --> G
```

#### Core Components:
1. **Tax Jurisdiction Resolution Engine (`TaxJurisdictionResolutionService`)**:
   - Resolves country, state, region, and sourcing rule (Origin vs. Destination).
   - Handles multi-tier matching: direct (country, state), domestic fallback (e.g., India TG vs. Inter-State IGST), country-level, and `GLOBAL_DEFAULT` for zero-rated cross-border supplies.
2. **Deterministic Calculation Service (`TaxCalculationService`)**:
   - High-precision monetary arithmetic via Java `BigDecimal` (`HALF_UP`).
   - Supports both `TAX_EXCLUSIVE` and `TAX_INCLUSIVE` pricing modes.
   - Deconstructs compound and multiple tax components (e.g., CGST + SGST vs. IGST, California State + Local).
   - Evaluates B2B reverse charge and verified statutory exemptions.
   - Writes immutable calculation audit provenance into `billing_tax_calculation_records`.
3. **Tax Profile Management (`TaxProfileService`)**:
   - Maintains verified tax identities (GSTIN, VAT, EIN).
   - Enforces strict tenant isolation and IDOR prevention via `BillingOwnershipGuard`.
   - Protects sensitive tax numbers via PCI-style masking (`36AA****1Z8`).
4. **Configuration & Governance Console (`TaxConfigurationService`)**:
   - Draft-to-Published rule lifecycle with mathematical component sum validation and effective-date conflict prevention.
   - Non-destructive rule retirement and calculation sandbox simulator.

---

### 3. Tenant Isolation and Security

- **IDOR Defense**: All customer tax profile reads and mutations are gated through `BillingOwnershipGuard.assertCanAccessBillingAccount` and `assertCanManageBillingAccount`.
- **Role Verification**: Super Admin configuration endpoints require `hasAnyRole('ADMIN', 'SUPER_ADMIN')`.
- **Data Protection**: Tax registration numbers are sanitized, validated with country-specific regex, and masked in response payloads.
- **Fail-Safe Behavior**: If a requested jurisdiction is unsupported and no active global fallback is configured, the engine throws an explicit `UnsupportedTaxJurisdictionException`, preventing silent zero-tax corruption.
