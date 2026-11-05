# HUSP Module 26 — Score Formula and Normalization

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Composite Score Formula

For any candidate $c$ with a valid retrieval score $S_{\text{base}} \in [0.0, 10000.0]$:

$$S_{\text{composite}}(c) = \min\Big(10000.0,\; S_{\text{base}}(c) + B_{\text{skills}}(c) + B_{\text{headline}}(c) + B_{\text{location}}(c)\Big)$$

rounded deterministically to 4 decimal places (`Math.round(raw * 10000.0d) / 10000.0d`).

### Signal Contributions

1. **Skill Match Boost ($B_{\text{skills}} \in [0.0, 4.50]$)**:
   $$B_{\text{skills}}(c) = \min\left(4.50,\; 1.50 \times N_{\text{primary\_skills}} + 0.75 \times N_{\text{synonym\_skills}}\right)$$
   where each normalized candidate skill (lowercased, whitespace-normalized, up to 30 skills evaluated) is credited at most once.

2. **Headline Match Boost ($B_{\text{headline}} \in [0.0, 2.00]$)**:
   $$B_{\text{headline}}(c) = \begin{cases} 2.00 & \text{if full normalized query phrase matches word-bounded headline} \\ \min(1.50,\; 0.75 \times N_{\text{headline\_tokens}}) & \text{if } N_{\text{headline\_tokens}} \ge 1 \text{ primary query tokens match} \\ 0.75 & \text{if a synonym alternative matches word-bounded headline} \\ 0.00 & \text{otherwise} \end{cases}$$

3. **Location Alignment Boost ($B_{\text{location}} \in \{0.00, 0.50\}$)**:
   $$B_{\text{location}}(c) = \begin{cases} 0.50 & \text{if any primary query token (length } \ge 2\text{) matches word-bounded location} \\ 0.00 & \text{otherwise} \end{cases}$$

---

## 2. Deterministic Tie-Breaking

When two candidates have equal valid composite scores ($S_{\text{composite}}(a) = S_{\text{composite}}(b)$):
1. Primary tie-breaker: `entityId ASC` (`CandidateSearchResultDto.getId()`).
2. Secondary tie-breaker: `canonicalId ASC` (`candidate:<id>`).

