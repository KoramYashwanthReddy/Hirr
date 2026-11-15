# Module 22: Ticket Categories, Subcategories, Tags & Configurable Custom Fields

## 1. Architectural Overview

Module 22 implements **Phase 5 (Ticket Lifecycle & Interaction Management)**, Module 2 of 5 of HirrApp's 120-module Enterprise Support System roadmap.

Building directly upon the foundational ticket ingestion engine of Module 21, Module 22 introduces a flexible, data-driven support taxonomy and custom-field mechanism:
1. **Configurable Hierarchical Categories & Subcategories**: Administrators can define multi-level issue taxonomies without code changes. Parent-child relationships are strictly validated server-side.
2. **Controlled Support Tagging**: Tags are normalized to canonical lowercase alphanumeric form, deduplicated, and associated via a normalized join table (`support_ticket_tag_associations`).
3. **Data-Driven Custom Field Engine**: Strongly-typed custom fields (`TEXT`, `LONG_TEXT`, `NUMBER`, `BOOLEAN`, `DATE`, `SINGLE_SELECT`) configured per category, subcategory, or globally, with audience isolation (`ALL`, `CUSTOMER`, `AGENT`).
4. **Server-Enforced Validation Contract**: Custom field values are validated against type constraints, length bounds, numeric ranges, date formats, and select options before persistence.
5. **Historical Integrity & Immutability**: Classification deactivation never alters, deletes, or corrupts existing ticket records.

---

## 2. Domain & Data Architecture

### 2.1 Database Schema (Migration `V238_1`)

- `support_ticket_categories`:
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `code`: `VARCHAR(64) NOT NULL UNIQUE` (e.g. `PAYMENTS_SUBSCRIPTIONS`)
  - `name`: `VARCHAR(128) NOT NULL`
  - `description`: `TEXT`
  - `is_active`: `BOOLEAN NOT NULL DEFAULT TRUE`
  - `display_order`: `INT NOT NULL DEFAULT 0`
  - `applicable_scope`: `VARCHAR(32) NOT NULL DEFAULT 'ALL'`

- `support_ticket_subcategories`:
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `category_id`: `BIGINT NOT NULL REFERENCES support_ticket_categories(id) ON DELETE CASCADE`
  - `code`: `VARCHAR(64) NOT NULL UNIQUE`
  - `name`: `VARCHAR(128) NOT NULL`
  - `is_active`: `BOOLEAN NOT NULL DEFAULT TRUE`
  - `display_order`: `INT NOT NULL DEFAULT 0`

- `support_ticket_tags`:
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `tag_key`: `VARCHAR(64) NOT NULL UNIQUE` (e.g. `payment-failure`)
  - `name`: `VARCHAR(128) NOT NULL`
  - `is_active`: `BOOLEAN NOT NULL DEFAULT TRUE`
  - `scope`: `VARCHAR(32) NOT NULL DEFAULT 'GLOBAL'`
  - `usage_count`: `INT NOT NULL DEFAULT 0`

- `support_ticket_tag_associations`:
  - `ticket_id`: `BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE`
  - `tag_id`: `BIGINT NOT NULL REFERENCES support_ticket_tags(id) ON DELETE CASCADE`
  - `PRIMARY KEY (ticket_id, tag_id)`

- `support_custom_field_definitions`:
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `field_key`: `VARCHAR(64) NOT NULL UNIQUE` (e.g. `affected_amount`)
  - `label`: `VARCHAR(128) NOT NULL`
  - `field_type`: `VARCHAR(32) NOT NULL` (`TEXT`, `LONG_TEXT`, `NUMBER`, `BOOLEAN`, `DATE`, `SINGLE_SELECT`)
  - `is_required`: `BOOLEAN NOT NULL DEFAULT FALSE`
  - `is_active`: `BOOLEAN NOT NULL DEFAULT TRUE`
  - `category_id`: `BIGINT REFERENCES support_ticket_categories(id) ON DELETE SET NULL`
  - `subcategory_id`: `BIGINT REFERENCES support_ticket_subcategories(id) ON DELETE SET NULL`
  - `audience`: `VARCHAR(32) NOT NULL DEFAULT 'ALL'` (`ALL`, `CUSTOMER`, `AGENT`)
  - `options_json`: `TEXT` (JSON array of options for selection types)
  - `min_length`, `max_length`, `min_value`, `max_value`, `default_value`
  - `version`: `BIGINT NOT NULL DEFAULT 1`

- `support_ticket_custom_field_values`:
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `ticket_id`: `BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE`
  - `field_id`: `BIGINT NOT NULL REFERENCES support_custom_field_definitions(id) ON DELETE CASCADE`
  - `field_key`: `VARCHAR(64) NOT NULL`
  - `field_type`: `VARCHAR(32) NOT NULL`
  - `value_text`: `TEXT`
  - `value_number`: `DOUBLE PRECISION`
  - `value_boolean`: `BOOLEAN`
  - `value_date`: `DATE`
  - `CONSTRAINT uq_ticket_field UNIQUE (ticket_id, field_id)`

---

## 3. Classification Validation & Security Guarantees

| Invariant | Enforcement Mechanism |
| :--- | :--- |
| **Hierarchical Validation** | Subcategories must belong strictly to the specified parent category. Mismatches throw `BadRequestException`. |
| **Active Taxonomy Policy** | Inactive categories, subcategories, or tags are rejected for new ticket submissions. |
| **Server-Side Field Validation** | Type constraints (`NUMBER`, `DATE`, `BOOLEAN`), length bounds, and option lists are validated server-side. |
| **Audience Isolation** | Agent-only custom fields are strictly filtered out from customer-facing query endpoints and creation payloads. |
| **Tag Deduplication** | Tag keys are normalized to lowercase; duplicate associations on a ticket are safely merged. |
| **Backward Compatibility** | Unclassified ticket submissions (omitting category/tags/custom fields) remain fully supported. |

