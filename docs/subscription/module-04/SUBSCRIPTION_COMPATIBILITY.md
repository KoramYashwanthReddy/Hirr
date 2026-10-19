# HirrApp Subscription Platform — Module 04: Subscription Compatibility & Grandfathering

## 1. Zero-Disruption Subscription Linking

In the existing HirrApp architecture, subscriptions are persisted in `billing_subscriptions` with a foreign key column `plan_id BIGINT NOT NULL`.

Module 04 extends this model cleanly:
* **Preserved:** `plan_id` remains intact, referencing the stable plan definition in `billing_subscription_plans`.
* **Added:** `plan_version_id BIGINT NULL`, referencing the exact immutable `billing_plan_versions` record under which the subscription was initiated.

```
+------------------------------------+
|       billing_subscriptions        |
+------------------------------------+
| id: BIGSERIAL                      |
| plan_id: BIGINT                    |---------> billing_subscription_plans (Stable Identity)
| plan_version_id: BIGINT            |---------> billing_plan_versions (Immutable Terms)
| current_price: NUMERIC(12, 2)      |
| status: SubscriptionStatus         |
+------------------------------------+
```

---

## 2. Grandfathered Pricing Guarantee

1. When a new plan version is published with revised pricing, higher quotas, or modified trial terms:
   * **New Subscribers:** Automatically bound to the newly published version.
   * **Existing Subscribers:** Continue referencing their historical `plan_version_id`. Their billing price (`current_price`) and entitlements remain unchanged.
2. In Module 09 (Upgrades, Downgrades & Proration), an explicit customer-authorized plan migration workflow will allow migrating grandfathered subscribers to modern plan versions. Ordinary catalog updates never alter existing subscriptions without authorization.
