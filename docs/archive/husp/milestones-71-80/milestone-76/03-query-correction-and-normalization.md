# HUSP Module 76 — Query Correction and Normalization

### 1. Architectural Purpose

Recruiters frequently submit typographical mistakes, inverted numerical boundaries, or unclosed syntax markers. The **Deterministic Query Correction Engine (`DeterministicQueryCorrectionEngine`)** detects and explains these defects with zero speculation.

---

### 2. Typographical Spelling Corrections

A high-performance lookup table resolves common technical and geographical misspellings:

| Input Token | Corrected Canonical Term | Category |
| :--- | :--- | :--- |
| `sprng`, `springg` | `Spring Boot` | Framework |
| `jva`, `jav` | `Java` | Language |
| `pytn`, `pythn` | `Python` | Language |
| `kubernets`, `kubernetis` | `Kubernetes` | Cloud/DevOps |
| `dockr`, `dokcer` | `Docker` | Cloud/DevOps |
| `anglar` | `Angular` | Framework |
| `posgres`, `postgre` | `PostgreSQL` | Database |
| `typescrpt`, `typscript` | `TypeScript` | Language |
| `kotln` | `Kotlin` | Language |
| `azur` | `Azure` | Cloud/DevOps |
| `micoservices` | `Microservices` | Architecture |
| `mangodb` | `MongoDB` | Database |
| `elsticsearch` | `Elasticsearch` | Search Engine |
| `bangalore`, `bengalor` | `Bengaluru` | Location |
| `hyderabd`, `hydrabad` | `Hyderabad` | Location |
| `bombay` | `Mumbai` | Location |

---

### 3. Inverted Numeric Range Order Verification

Recruiters specifying numeric boundaries sometimes invert minimum and maximum values (e.g. `experience:5-3` or `salary:150-100`):
- **Detection**: Evaluates regex pattern `(?i)\b(experience|exp|salary|ctc):(\d+)-(\d+)\b`.
- **Validation**: If `min > max`, flags a `RANGE_INVERSION` correction.
- **Suggestion**: Inverts the values to `experience:3-5` and displays:
  > *"Minimum experience (5) exceeds maximum (3). Inverted to 3-5."*

---

### 4. Syntactic Closure Corrections

- **Unclosed Double Quotes**: An odd number of `"` characters triggers a `SYNTAX_CLOSURE` warning recommending adding a trailing `"`.
- **Unclosed Parentheses**: When open count `(` exceeds close count `)`, recommends appending missing `)`.

