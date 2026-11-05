# HUSP Module 26 — Test and Verification Report

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Executed Command & Build Summary

- **Command**: `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml`
- **Exit Code**: `0` (`BUILD SUCCESS`)
- **Total Search Service Tests Run**: `331` (`0` failures, `0` errors, `0` skipped)
- **Total Workspace Tests**: `465` (`331` in `hyrrapp-search-service`, `91` in `hyrrapp-common`, `43` in `hyrrapp-jobs-service`)

---

## 2. Module 26 Automated Test Suites

1. **`CandidateRelevanceRankingStrategyTest` (7 unit tests)**:
   - `registersCandidateStrategyExclusivelyForCandidateDomain`: Verifies `CandidateRelevanceRankingStrategy` (`CANDIDATE_QUERY_RELEVANCE_V1`) is registered exclusively for `SearchEntityType.CANDIDATE` while `JOB`, `COMPANY`, and `DOCUMENT` remain on `BASELINE_RETRIEVAL_SCORE_V1`.
   - `computesDocumentedCompositeScoreAndClassifiesMatchTiers`: Verifies exact skill (`+1.50`), synonym skill (`+0.75`), headline phrase (`+2.00`), headline token (`+0.75`), and location (`+0.50`) boosts, match quality tiers (`STRONG_MATCH`, `PARTIAL_MATCH`, `WEAK_OR_BROAD_MATCH`), and final candidate ordering.
   - `capsSkillMatchBoostAtConfiguredMaximum`: Verifies `MAX_SKILL_MATCH_BOOST = 4.50` ceiling when more than 3 skills match.
   - `handlesMissingFieldsAndInvalidScoresSafelyWithoutFabrication`: Verifies null `skills`, null `headline`, null `location`, and `null`/`NaN` retrieval scores never throw exceptions, never penalize missing optional fields, and never fabricate numeric scores (`score` remains `null`).
   - `boundsLongTextAndKeepsDistinctCandidatesWithSameNameSeparate`: Verifies bounded string/list processing (`MAX_FIELD_CHARS_ANALYZED = 256`, `MAX_SKILLS_EVALUATED = 30`) and confirms distinct candidates sharing the same `fullName` remain distinct.
   - `preservesExplicitCandidateSortWithoutRelevanceOverride`: Verifies `experience_desc` explicit sort is preserved (`EXPLICIT_SORT_PRESERVED`) without being re-ordered by `CandidateRelevanceRankingStrategy`.
   - `confirmsIdentityProxiesAndProhibitedAttributesNeverInfluenceScore`: Verifies `fullName`, `avatarUrl`, `userId`, `currentCompany`, and demographic attributes have zero effect on `compositeScore`.

2. **`CandidateRelevanceRankingApiIntegrationTest` (3 `@SpringBootTest` MockMvc tests)**:
   - `ranksStrongCandidateMatchesFirstTieBreaksDeterministicallyAndExcludesPrivateProfiles`: Verifies `POST /api/v1/search` with `ROLE_RECRUITER` ranks stronger skill/headline matches first, tie-breaks equal composite scores by `id ASC` (`6001`, `6002`, `6003`), and excludes `publicProfile = false` candidates (`6004`).
   - `preservesExplicitCandidateExperienceSortWithoutRelevanceOverride`: Verifies `sort: "experience_desc"` orders candidates by `experienceYears DESC` (`6003`, `6001`, `6002`).
   - `rejectsUnauthorizedRoleForCandidateDomainSearch`: Verifies `ROLE_CANDIDATE` receives HTTP `403 Forbidden` when attempting to search `entityTypes: ["candidate"]`.

