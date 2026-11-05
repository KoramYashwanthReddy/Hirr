# HUSP Module 80: Security, Privacy, and Regulatory Governance

## 1. Compliance and Regulatory Alignment

In enterprise HR and recruitment technology, automated ranking systems are subject to strict legal scrutiny (e.g., EU AI Act high-risk classification for recruitment, NYC Local Law 144 automated employment decision tools, GDPR Article 22 automated decision making).

Module 80 fulfills key governance mandates:
1. **Explainable AI (XAI)**:
   Every ranking output can be dissected into deterministic, human-readable scoring components.
2. **Deterministic Reproducibility**:
   Given identical candidate records, user preferences, and queries, the ranking decision trace generates identical results.
3. **No Black-Box ML in Candidate Ranking**:
   Ranking does not rely on opaque deep-learning embeddings or uninterpretable neural nets. All weights are explicit, auditable, and versioned (`v1.0.0`).

---

## 2. Tenant Isolation & Data Privacy

1. **Multi-Tenant Boundary Enforcement**:
   The explainability engine resolves candidates and requisitions strictly within the authenticated user's tenant context. Cross-company or unauthorized candidates cannot be queried.
2. **Confidential PII Redaction**:
   Evidence text extracts only public or authorized resume fields (e.g., public headlines, recognized skills). Sensitive personal identifiable information (date of birth, residential address, current compensation, national identity numbers) is excluded from evidence logs and snippets.
3. **Personalization Privacy**:
   Recruiter personalization preferences remain private to the recruiter and their team. They are never published to candidates or external parties.
4. **Audit Trails**:
   Every ranking explanation includes a generated `explanationId` and `calculatedAt` timestamp for audit reproduction and compliance verification.

