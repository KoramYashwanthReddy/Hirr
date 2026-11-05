# Hirr Unified Search Platform (HUSP) — Module 71
## Preference Categories and Validation Framework

### 1. The Six Canonical Preference Categories

User search preferences are structured across six discrete categories defined by the `PreferenceCategory` enumeration:

| Category Enum | Display Name | Canonical Fields | Boost Range | Validation Constraints |
|:---|:---|:---|:---|:---|
| `LOCATION` | Location & Mobility | `preferredLocations` (List<String>), `remoteOnly` (Boolean), `locationBoostWeight` (Double) | $[0.0, 1.0]$ | Max 10 locations, strings trimmed, 0.0 <= weight <= 1.0 |
| `EMPLOYMENT` | Employment Types | `preferredEmploymentTypes` (List<String>), `employmentBoostWeight` (Double) | $[0.0, 1.0]$ | Valid values: FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP |
| `EXPERIENCE` | Experience Range | `minExperienceYears` (Integer), `maxExperienceYears` (Integer), `experienceBoostWeight` (Double) | $[0.0, 1.0]$ | $0 \le \text{min} \le \text{max} \le 50$, min <= max required |
| `SKILLS` | Skill Proficiencies | `preferredSkills` (List<String>), `requiredSkills` (List<String>), `skillBoostWeight` (Double) | $[0.0, 1.0]$ | Max 25 skills, strings trimmed and canonicalized |
| `INDUSTRY` | Industry & Department | `preferredIndustries` (List<String>), `preferredDepartments` (List<String>), `industryBoostWeight` (Double) | $[0.0, 1.0]$ | Max 10 entries per list, sanitized |
| `PRESENTATION` | UI & View Defaults | `defaultSort` (String), `defaultPageSize` (Integer), `defaultDomain` (String), `filterSidebarDefaultOpen` (Boolean), `compactCardView` (Boolean) | N/A | Sort in {relevance, recent, connections}, PageSize in {10, 20, 30, 50} |

### 2. Validation Rules & Defensive Safeguards

1. **Range Bounds Invariant**:
   - `minExperienceYears` cannot exceed `maxExperienceYears`. If violated, a `400 BAD_REQUEST` with explicit diagnostic message is returned.
2. **Weight Bounds Invariant**:
   - All category boost weights (`locationBoostWeight`, `employmentBoostWeight`, `experienceBoostWeight`, `skillBoostWeight`, `industryBoostWeight`) must lie in $[0.0, 1.0]$. Values outside this range are rejected.
3. **Array Sanitization**:
   - String lists are de-duplicated, stripped of surrounding whitespace, and filtered to remove empty tokens.
4. **Optimistic Locking**:
   - Entities incorporate JPA `@Version` optimistic concurrency tokens (`version` column), preventing concurrent update overwrites.

