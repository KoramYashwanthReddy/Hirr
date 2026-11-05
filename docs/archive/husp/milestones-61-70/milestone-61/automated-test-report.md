# HUSP Module 61 — Automated Test Report

## 1. Test Execution Summary

- **Test Suite**: `com.hyrrapp.search.booleanquery.AdvancedBooleanSearchAndQueryOperatorsTest`
- **Execution Date**: 2026-11-02T16:19:09+05:30
- **Total Test Cases**: 26 unit tests + 12 handover regression tests = 38 total tests
- **Passed**: 38 (100%)
- **Failures / Errors**: 0
- **Skipped**: 0
- **Frontend Test Suite**: 752 passing tests across 105 suites (0 failures).

---

## 2. Test Matrix & Results Breakdown

| Category | Test Case Name | Target Behavior | Result |
| :--- | :--- | :--- | :--- |
| **Tokenization** | `testBasicTokenization` | Scans terms, case-insensitive operators, quotes | PASS |
| **Tokenization** | `testOperatorsAndGrouping` | Scans parentheses, `AND`, `OR`, `NOT` | PASS |
| **Tokenization** | `testTechnicalIdentifiersPreserved` | Preserves `C++`, `C#`, `.NET`, `Node.js` | PASS |
| **Tokenization** | `testUnclosedQuoteThrowsException` | Detects unclosed quotes with offset | PASS |
| **Tokenization** | `testFieldQualifierExtraction` | Extracts `skill:Java` and `title:"Architect"` | PASS |
| **Parsing** | `testSimpleConjunction` | Builds binary `AndNode` from `Java AND Spring` | PASS |
| **Parsing** | `testSimpleDisjunction` | Builds binary `OrNode` from `Java OR Python` | PASS |
| **Parsing** | `testSimpleNegation` | Builds `AndNode` with `NotNode` child | PASS |
| **Parsing** | `testExactPhraseParsing` | Preserves exact phrases in `PhraseNode` | PASS |
| **Parsing** | `testImplicitAnd` | Interprets `Java Spring` as implicit `AND` | PASS |
| **Parsing** | `testGroupedExpressions` | Evaluates parentheses with highest precedence | PASS |
| **Parsing** | `testOperatorPrecedence` | Verifies `NOT` > `AND` > `OR` hierarchy | PASS |
| **Parsing** | `testInvalidSyntaxThrowsValidationException` | Rejects `AND Java`, `Java OR`, `Java AND OR` | PASS |
| **Parsing** | `testEmptyParenthesesRejected` | Rejects empty grouping `()` | PASS |
| **Guardrails** | `testQueryLengthExceeded` | Rejects queries > 200 characters | PASS |
| **Guardrails** | `testMaxTokensExceeded` | Rejects queries > 30 tokens | PASS |
| **Guardrails** | `testNestingDepthExceeded` | Rejects AST nesting > 5 levels | PASS |
| **Guardrails** | `testMaxOrClausesExceeded` | Rejects disjunctions > 10 | PASS |
| **Guardrails** | `testPureNegationRejected` | Rejects pure negations (`NOT Android`) | PASS |
| **Field Governance**| `testUnmappedFieldRejected` | Rejects unknown field prefixes | PASS |
| **Field Governance**| `testRestrictedFieldForGeneralUserRejected` | Enforces RBAC on sensitive fields | PASS |
| **OpenSearch** | `testTranslateTerm` | Generates `multi_match` for plain terms | PASS |
| **OpenSearch** | `testTranslatePhrase` | Generates `match_phrase` for quoted phrases | PASS |
| **OpenSearch** | `testTranslateAndWithNot` | Generates `bool.must` and `bool.must_not` | PASS |
| **OpenSearch** | `testTranslateOr` | Generates `bool.should` with min_match=1 | PASS |
| **OpenSearch** | `testTranslateFieldSpecificQuery` | Generates targeted field match | PASS |
| **Security** | `testTenantIsolationInvariant` | Guarantees user query cannot escape tenant filter | PASS |
| **Compatibility**| `testLegacyKeywordCompatibility` | Plain keywords behave identically | PASS |

