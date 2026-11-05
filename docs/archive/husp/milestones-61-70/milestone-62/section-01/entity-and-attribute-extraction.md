# HUSP Module 62 — Entity and Attribute Extraction

## 1. Entity Extraction Model

Entity extraction maps unstructured word sequences from user sentences into strongly typed recruitment domain attributes. All mappings are validated against `NaturalLanguageEntityDictionary` to eliminate hallucination or false matches.

---

## 2. Supported Entity Categories

### 2.1 Technical & Professional Skills

- **Extraction Methodology**: Case-insensitive substring and boundary token matching.
- **Canonical Skill Examples**:
  - `Java`, `Spring Boot`, `Python`, `PostgreSQL`, `Kotlin`, `Android`, `Docker`, `Kubernetes`, `AWS`, `React`, `Node.js`, `Go`, `TypeScript`, `Microservices`, `REST APIs`, `Kafka`, `Redis`.
- **Aliases & Canonical Resolution**:
  - `"spring"` $\rightarrow$ `Spring Boot` (when context indicates backend framework).
  - `"postgres"` $\rightarrow$ `PostgreSQL`.
  - `"k8s"` $\rightarrow$ `Kubernetes`.
  - `"golang"` $\rightarrow$ `Go`.

### 2.2 Job Titles & Roles

- **Extraction Methodology**: Boundary matching on word and phrase patterns, supporting compound nouns and plural inflections.
- **Canonical Title Examples**:
  - `Java Developer` (matches `"java developer"`, `"java developers"`).
  - `Backend Developer` (matches `"backend developer"`, `"backend developers"`).
  - `Frontend Developer` (matches `"frontend developer"`, `"frontend developers"`).
  - `Full Stack Developer` (matches `"full stack developer"`, `"fullstack engineer"`).
  - `DevOps Engineer` (matches `"devops engineer"`, `"devops engineers"`).
  - `Data Engineer`, `Cloud Architect`, `Product Manager`, `QA Automation Engineer`.

### 2.3 Geographical Locations

- **Extraction Methodology**: Prepositional triggers (`in`, `at`, `around`, `near`, `based in`) followed by city name or regional center.
- **Canonical Locations**:
  - `Hyderabad`, `Bengaluru` (aliases: `"Bangalore"`, `"BLR"`), `Mumbai`, `Delhi`, `Pune`, `Chennai`, `Kolkata`, `Noida`, `Gurgaon` (`Gurugram`), `San Francisco`, `New York`, `London`.

### 2.4 Work Modes

- **Extraction Methodology**: Direct token match with optional suffix (`role`, `job`, `work`).
- **Canonical Work Modes**:
  - `REMOTE` (matches `"remote"`, `"work from home"`, `"wfh"`).
  - `HYBRID` (matches `"hybrid"`, `"flexible"`).
  - `ONSITE` (matches `"on-site"`, `"onsite"`, `"in-office"`).

### 2.5 Seniority Levels

- **Extraction Methodology**: Modifier prefix attached to job title or experience clause.
- **Canonical Seniority Levels**:
  - `Junior` (aliases: `"entry-level"`, `"fresher"`, `"associate"`).
  - `Mid-Level` (aliases: `"mid"`, `"intermediate"`).
  - `Senior` (aliases: `"sr"`, `"senior"`).
  - `Lead` (aliases: `"tech lead"`, `"team lead"`).
  - `Principal` (aliases: `"staff"`, `"principal"`, `"distinguished"`).

### 2.6 Educational Degrees

- **Extraction Methodology**: Qualification keywords.
- **Canonical Degrees**:
  - `Bachelor's` (aliases: `"btech"`, `"b.tech"`, `"be"`, `"b.e"`, `"bsc"`, `"bachelor"`).
  - `Master's` (aliases: `"mtech"`, `"m.tech"`, `"ms"`, `"m.s"`, `"mba"`, `"master"`).
  - `PhD` (aliases: `"ph.d"`, `"doctorate"`).

---

## 3. Order Preservation & Precedence

To preserve user intent accurately, extracted skills and job titles are sorted in memory according to their character index of appearance in the original input string. 

For example, given:
`"Find Java developers with Kotlin experience"`
The parser guarantees:
- `extractedSkills = ["Java", "Kotlin"]`
- `compiledBooleanQuery = "Java AND Kotlin"`
This prevents alphabetical scrambling (e.g. `Kotlin AND Java`), maintaining exact semantic alignment with user phrasing.

