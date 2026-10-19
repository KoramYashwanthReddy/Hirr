# MODULE 24: JURISDICTION RESOLUTION & VERSIONED RULES ENGINE

---

### 1. Jurisdiction Resolution Flow

Jurisdiction resolution evaluates the legal jurisdiction applicable to the transaction based on the seller's registered establishment (origin) and the customer's validated billing address (destination).

```mermaid
flowchart TD
    Start[Input Address / Billing Account] --> CheckState{State / Region Provided?}
    CheckState -- Yes --> DirectMatch{Direct Match in billing_tax_jurisdictions?}
    DirectMatch -- Yes --> UseJurisdiction[Return Matched Jurisdiction]
    DirectMatch -- No --> CheckIndia{Country == 'IN'?}
    CheckIndia -- Yes --> IsTG{State == 'TG'?}
    IsTG -- Yes --> UseTG[Return IN-TG Intra-State]
    IsTG -- No --> UseInter[Return IN-INTER Inter-State IGST]
    CheckIndia -- No --> CheckCountryLevel[Lookup Country-Level Jurisdiction]
    CheckState -- No --> CheckCountryLevel
    CheckCountryLevel --> FoundCountry{Found Active Country?}
    FoundCountry -- Yes --> ReturnCountry[Return Country Jurisdiction]
    FoundCountry -- No --> GlobalFallback{GLOBAL_DEFAULT Active?}
    GlobalFallback -- Yes --> ReturnGlobal[Return GLOBAL_DEFAULT Zero-Rated]
    GlobalFallback -- No --> ThrowError[Throw UnsupportedTaxJurisdictionException]
```

---

### 2. Supported Seed Jurisdictions

| Jurisdiction Code | Country | State/Region | Name | Sourcing Rule | Currency | Reverse Charge | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `IN-TG` | `IN` | `TG` | India - Telangana (Intra-State) | DESTINATION | INR | Yes | ACTIVE |
| `IN-INTER` | `IN` | *null* | India - Inter-State (IGST) | DESTINATION | INR | Yes | ACTIVE |
| `US-CA` | `US` | `CA` | United States - California | DESTINATION | USD | No | ACTIVE |
| `US-NY` | `US` | `NY` | United States - New York | DESTINATION | USD | No | ACTIVE |
| `GB` | `GB` | *null* | United Kingdom - VAT | DESTINATION | GBP | Yes | ACTIVE |
| `EU-DE` | `DE` | *null* | Germany - VAT | DESTINATION | EUR | Yes | ACTIVE |
| `GLOBAL_DEFAULT` | `XX` | *null* | Global Export (Zero-Rated) | ORIGIN | USD | Yes | ACTIVE |

---

### 3. Rule Versioning and Controlled Lifecycle

Tax rules follow a strict immutable lifecycle:
1. **DRAFT**: Created by Super Admin. Mutable. Validated for dates and component sums before transition.
2. **PUBLISHED**: Active and eligible for resolution within `effective_from` and `effective_to`.
3. **SUSPENDED**: Temporarily deactivated due to pending policy review.
4. **RETIRED**: Superseded by a newer rule version. Remains immutable for historical invoice provenance.

#### Rule Validation Invariants:
- Sum of individual component rates (`TaxRuleComponentEntity.rate`) MUST exactly match `totalTaxRate`.
- `effectiveTo` must be equal to or greater than `effectiveFrom`.
- Published rules are immutable; changes require creating version $N+1$ or a superseding rule identifier.
