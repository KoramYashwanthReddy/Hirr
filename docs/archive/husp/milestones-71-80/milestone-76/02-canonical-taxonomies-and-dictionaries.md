# HUSP Module 76 — Canonical Taxonomies and Dictionaries

### 1. Overview

To prevent hallucinations, false equivalencies, and inconsistent search results, Module 76 relies on curated, in-memory canonical taxonomies spanning Skills, Standardized Job Titles, and Geographic Locations.

---

### 2. Canonical Skill Taxonomy (`CanonicalSkillDictionary`)

The Skill Dictionary indexes ~150 canonical technical and recruitment skills across 6 technical categories:
- **Languages**: Java, Python, JavaScript, TypeScript, Go, C++, C#, Kotlin, Swift, Rust, SQL, HTML5, CSS3.
- **Frameworks & Libraries**: Spring Boot, React, Angular, Vue.js, Node.js, Express.js, Next.js, Django, FastAPI, ASP.NET Core, Hibernate.
- **Cloud & DevOps**: AWS, Kubernetes, Docker, Terraform, Google Cloud Platform, Microsoft Azure, CI/CD, Jenkins, Linux.
- **Databases & Storage**: PostgreSQL, MySQL, MongoDB, Redis, Elasticsearch, OpenSearch, Kafka, RabbitMQ, Snowflake.
- **Architecture**: Microservices, REST API, GraphQL, Event-Driven Architecture, Distributed Systems.
- **Testing & Quality**: JUnit, Mockito, Selenium, Cypress, Jest.

#### Synonym Mapping Rules
Synonyms map directly to canonical skills without creating inaccurate equivalencies:
- `k8s` / `k8s` -> `Kubernetes`
- `ts` -> `TypeScript`
- `js` -> `JavaScript`
- `py` -> `Python`
- `spring` / `spring framework` -> `Spring Boot`
- `postgres` / `postgre` -> `PostgreSQL`
- `gcp` -> `Google Cloud Platform`

#### Complementary Skill Relationships
When a user provides an active skill set, the dictionary predicts logical complementary skills:
- Given `Java` -> suggests `Spring Boot`, `Microservices`, `Hibernate`, `PostgreSQL`, `Docker`, `Kafka`.
- Given `React` -> suggests `TypeScript`, `JavaScript`, `Redux`, `Next.js`, `HTML5`.
- Given `Python` -> suggests `Django`, `FastAPI`, `Pandas`, `Docker`, `AWS`.

---

### 3. Canonical Job Title Taxonomy (`CanonicalJobTitleDictionary`)

Standardized job titles strictly preserve seniority level and functional domain:
- **Seniority Levels**: `ENTRY`, `MID`, `SENIOR`, `LEAD`, `STAFF`, `PRINCIPAL`, `MANAGEMENT`.
- **Functions**: `SOFTWARE_ENGINEERING`, `DATA`, `DEVOPS`, `QA`, `PRODUCT`, `DESIGN`.

#### Strict Seniority Preservation
- `Software Engineer` (MID) != `Senior Software Engineer` (SENIOR) != `Staff Software Engineer` (STAFF).
- Search suggestions never conflate different seniority tiers as synonyms.

---

### 4. Canonical Location Taxonomy (`CanonicalLocationDictionary`)

Locations represent verified administrative and remote categories:
- **Remote Hubs**: `Remote` (Worldwide), `Remote - India`, `Remote - US`, `Remote - Europe`.
- **Indian Technology Hubs**: `Bengaluru, Karnataka, India`, `Hyderabad, Telangana, India`, `Pune, Maharashtra, India`, `Mumbai, Maharashtra, India`, `Delhi NCR, India`, `Chennai, Tamil Nadu, India`.
- **Global Tech Hubs**: `San Francisco, CA, USA`, `New York, NY, USA`, `Seattle, WA, USA`, `Austin, TX, USA`, `London, UK`, `Berlin, Germany`, `Toronto, Canada`, `Singapore`, `Dubai, UAE`.

