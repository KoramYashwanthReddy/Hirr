# Module 07 — Calendar-Aware Date Arithmetic & Billing Anchor Policy

## 1. The Month-End Drift Problem
In naive billing implementations, repeated arithmetic using `now().plusMonths(1)` leads to permanent cycle drift:
- Jan 31 + 1 month = Feb 28.
- Feb 28 + 1 month = Mar 28 (The original 31st anchor is lost!).
- Mar 28 + 1 month = Apr 28.
Over a 12-month period, a customer anchored on the 31st would permanently shift their billing date to the 28th of every subsequent month.

---

## 2. HirrApp Month-End Snap & Anchor Day Preservation Policy
The `BillingScheduleCalculator` implements the **Anchor Day Preservation Policy**:
1. When a subscription starts, its original anchor day is captured (`anchorDay` between 1 and 31).
2. For any target month $M$ in year $Y$, the target month length is $L = \text{lengthOfMonth}(M, Y)$.
3. The boundary day is calculated as:
   $$\text{targetDay} = \min(\text{anchorDay}, L)$$
4. The time-of-day (hour, minute, second, nano) from the initial anchor is strictly preserved.
5. In months with fewer days than `anchorDay` (e.g. February, April, June, September, November), the boundary snaps to the last valid day of that month.
6. Crucially, in subsequent months with 31 days (e.g. March, May, July, August, October, December, January), the original anchor day is **restored**.

### 12-Month Verification Trace (Jan 31 Anchor):
- Jan 31 -> Feb 28/29 (snaps to last day of Feb)
- Feb 28/29 -> **Mar 31** (anchor day 31 restored!)
- Mar 31 -> **Apr 30** (snaps to 30)
- Apr 30 -> **May 31** (anchor day 31 restored!)
- May 31 -> **Jun 30** (snaps to 30)
- Jun 30 -> **Jul 31** (restored)
- Jul 31 -> **Aug 31** (preserved)
- Aug 31 -> **Sep 30** (snaps to 30)
- Sep 30 -> **Oct 31** (restored)
- Oct 31 -> **Nov 30** (snaps to 30)
- Nov 30 -> **Dec 31** (restored)
- Dec 31 -> **Jan 31** (restored)

Result: **Zero Cumulative Drift**.

---

## 3. Leap Year & Annual Billing Policy
When an annual subscription is anchored on February 29 (Leap Year):
- Year 1 (2024 - Leap): Feb 29
- Year 2 (2025 - Non-Leap): Feb 28
- Year 3 (2026 - Non-Leap): Feb 28
- Year 4 (2027 - Non-Leap): Feb 28
- Year 5 (2028 - Leap Year): **Feb 29** (anchor day 29 is restored!)

---

## 4. Time Zone Determinism
- All schedule calculations, comparisons, and persisted dates use UTC (`ZoneOffset.UTC`).
- The system never relies on the JVM default timezone (`TimeZone.getDefault()`), ensuring consistent behavior across diverse host server deployments.
