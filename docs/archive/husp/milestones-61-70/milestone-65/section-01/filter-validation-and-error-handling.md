# Module 65 — Filter Validation and Error Handling

## 1. Validation Rules
The `DynamicFilterCompositionEngine` enforces 6 deterministic validation checks:
1. **Field Existence**: Field must be recognized in `DynamicFilterMetadataRegistry` for the requested domain.
2. **Role Authorization**: Privileged fields require recruiter, admin, or owner roles.
3. **Operator Compatibility**: Operator must be included in the field definition's `supportedOperators`.
4. **Value Presence**: Non-unary operators must provide at least one valid value.
5. **Secondary Value Presence**: `BETWEEN` operators must provide a non-blank `secondaryValue`.
6. **Complexity Limits**: Group nesting depth $\le 5$, total rule count $\le 32$.

## 2. Error Response Structure
Validation failures return a standardized `400 Bad Request` with `ApiResponse.error`:
```json
{
  "success": false,
  "message": "Dynamic filter validation failed: Access denied: field 'salaryExpectation' requires recruiter or admin privileges.",
  "errorCode": "FILTER_VALIDATION_ERROR",
  "data": null
}
```
Client code surfaces these error messages gracefully without throwing unhandled JavaScript exceptions or freezing the search interface.

