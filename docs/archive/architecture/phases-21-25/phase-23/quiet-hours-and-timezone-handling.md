# Module 23 — Quiet Hours and Timezone Handling

## 1. Local Timezone Resolution and Validation

Quiet hours require accurate interpretation of the recipient's local wall-clock time:

1. **Validation**: All submitted timezones are validated against the standard Java `ZoneId.getAvailableZoneIds()` registry. Invalid identifiers fall back gracefully to `UTC` while logging a diagnostic warning.
2. **Time Format**: Window start and end times are validated using strict `HH:mm` format (`00:00` through `23:59`).
3. **Daylight Saving Time (DST)**: Times are converted dynamically using `ZonedDateTime.now(zoneId)`, automatically adjusting for standard-to-daylight shifts without static offset drift.

---

## 2. Quiet Hours Window Evaluation Logic

A quiet hours interval can either fall entirely within a single calendar day or cross midnight:

```mermaid
flowchart TD
    Eval["Evaluate Quiet Hours (start, end, userLocalTime)"]
    CheckCrossing{"start <= end?"}

    CheckCrossing -- "Same Day (e.g. 13:00 to 15:00)" --> SameDayCalc["active = (userLocalTime >= start && userLocalTime < end)"]
    CheckCrossing -- "Crosses Midnight (e.g. 22:00 to 08:00)" --> CrossCalc["active = (userLocalTime >= start || userLocalTime < end)"]

    SameDayCalc --> IsActive{"Is Active?"}
    CrossCalc --> IsActive

    IsActive -- Yes --> Defer["Quiet Hours Active: Defer Non-Essential Delivery"]
    IsActive -- No --> Permit["Quiet Hours Inactive: Proceed with Delivery"]
```

### Midnight Crossing Example:
- Configured: `start = "22:00"`, `end = "08:00"`, `timezone = "America/New_York"`.
- If New York time is `23:30`: `23:30 >= 22:00` is true -> Quiet hours **ACTIVE**.
- If New York time is `05:15`: `05:15 < 08:00` is true -> Quiet hours **ACTIVE**.
- If New York time is `14:00`: Neither condition is true -> Quiet hours **INACTIVE**.

---

## 3. Essential Purpose Bypass

Even when quiet hours are active, high-priority notifications bypass deferral:
- Category `SECURITY` and type `ACCOUNT_RECOVERY` are exempt.
- Urgency `HIGH` or purpose `ESSENTIAL_SECURITY_AND_COMPLIANCE` are dispatched immediately.
- Marketing, newsletter, and general recruitment updates are deferred until the quiet hours window closes.

