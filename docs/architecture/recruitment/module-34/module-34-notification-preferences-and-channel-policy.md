# Module 34 — Notification Preferences & Channel Policy

## 1. Preference Hierarchy & Channel Eligibility
User preferences are persisted per tenant and user in `notification_preferences`. For any standard notification, the following checks are enforced in `RecruitmentNotificationServiceImpl.isNotificationEligible`:

1. **Global Toggle:** If `preference.isEnabled() == false`, all optional communications are suppressed.
2. **Channel-Specific Toggles:**
   - If channel is `IN_APP` and `preference.isInAppNotificationsEnabled() == false`, in-app delivery is skipped.
   - If channel is `EMAIL` and `preference.isEmailNotificationsEnabled() == false`, email delivery is skipped.
3. **Category-Specific Toggles:** Application status, interview reminders, and general alerts check their respective category booleans.

## 2. Operationally Mandatory Notifications
Contractual, legal, and security-critical communications are flagged with `isMandatory = true`. 
- **Enforcement Rule:** If `isMandatory == true`, user opt-out preferences are strictly bypassed.
- **Scope of Mandatory Notices:**
  - Official Job Offers and Amendments.
  - Pre-Hire Background Verification Orders and Rejection Notices.
  - Final Hiring Confirmations and Onboarding Instructions.
  - Interview Cancellation Notices.
  - Account security and legal disclosures.
- **Compliance:** This distinction ensures enterprise compliance with contractual notice requirements while respecting user privacy for marketing or optional nudges.

