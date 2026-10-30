# Drop-Off, Rejection, and Withdrawal Analysis

## 1. Attrition Categorization

Candidate attrition is decomposed into company-driven rejections and candidate-driven withdrawals:

- **Company Rejections**:
  - Screening rejections (qualification or resume mismatch).
  - Post-interview rejections (technical or cultural evaluation outcome).
  - Post-offer rejections (failed pre-hire verification).
- **Candidate Withdrawals**:
  - Candidate accepted a competing offer.
  - Compensation misalignment.
  - Excessive interview latency or process fatigue.

## 2. Drop-Off Rate Formulation

$$\text{Drop-Off Count} = \text{Rejections Count} + \text{Withdrawals Count}$$

$$\text{Drop-Off Rate} = \frac{\text{Drop-Off Count}}{\text{Total Applications Received}} \times 100$$

## 3. Stage-Specific Drop-Off Tracking

Comparing historical entries across stages surfaces the exact stage where the largest candidate volume is lost:
- If drop-off is highest between `APPLIED` and `SCREENING`, job description criteria or sourcing channels need adjustment.
- If drop-off is highest after `INTERVIEW`, technical bar consistency or candidate expectations require calibration.

