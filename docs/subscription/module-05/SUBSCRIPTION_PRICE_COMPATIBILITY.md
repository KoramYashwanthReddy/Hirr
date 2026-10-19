# HirrApp Subscription Platform — Module 05: Subscription Price Protection & Compatibility

## 1. Overview & Business Principle

A fundamental rule of subscription commerce is:
> **Catalog price adjustments must NEVER silently rewrite the terms of an active, contracted customer subscription.**

When a SaaS provider increases a plan's price from $49/mo to $69/mo:
1. New customer signups receive the new $69/mo price.
2. Existing active customer subscriptions are **grandfathered** at their agreed price of $49/mo until an authorized business repricing, migration, or plan upgrade/downgrade event occurs (governed by Module 09 & 17).
3. Past invoices and financial records are permanent immutable historical snapshots that must never dynamically recalculate against current catalog prices.

---

## 2. Architectural Protection Mechanisms

### 2.1 Immutability of Subscribed Amount
In HirrApp's domain model:
- The subscription table (`billing_subscriptions`) explicitly stores:
  - `current_price`: `DECIMAL(10,2)` representing the customer's agreed contractual recurring amount.
  - `currency`: Explicit ISO currency of the contract.
  - `billing_interval`: Contractual billing period (`MONTHLY`, `YEARLY`, etc.).
  - `plan_version_id`: Pointer to the immutable plan version agreed upon at checkout.
- Updating `billing_plan_price_history` or `billing_plans.price` writes to catalog tables and **does not issue any UPDATE queries against `billing_subscriptions`**.

### 2.2 Historical Invoices & Financial Immutability
- Invoices stored in `billing_invoices` and transaction records in `billing_transactions` record `amount_due`, `subtotal`, `tax_amount`, and `total_amount` as fixed decimal snapshots taken at the time of charge generation.
- No invoice line dynamically references catalog prices; financial statements remain mathematically stable and GAAP-compliant.

---

## 3. Integration with Downstream Modules

| Downstream Module | Interaction Contract |
| :--- | :--- |
| **Module 06 (Billing Accounts)** | Customer billing accounts attach to subscriptions without altering pricing snapshots. |
| **Module 09 (Upgrades & Proration)** | Upgrades explicitly query `PricingEngineService.resolvePrice()` for the new tier and calculate delta proration against `subscription.getCurrentPrice()`. |
| **Module 12 (Checkout Orchestrator)** | Checkout orders are priced authoritatively via `PricingEngineService.resolvePrice()`; client-submitted amounts are rejected. |
| **Module 17 (Automated Renewals)** | Renewal charges charge `subscription.getCurrentPrice()`, preserving grandfathered rates until an explicit price-increase schedule is executed. |
| **Module 22 (Invoice Snapshots)** | Freezes line item prices into immutable invoice snapshots upon generation. |
