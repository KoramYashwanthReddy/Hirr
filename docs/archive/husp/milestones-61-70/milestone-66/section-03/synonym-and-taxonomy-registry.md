# Module 66: Synonym and Taxonomy Registry

## 1. Overview and Purpose

The `SkillTaxonomyRegistry` acts as the server-side single source of truth for all standardized recruitment skill classifications across HirrApp. It eliminates guesswork and prevents false mismatches due to minor naming variances while preventing over-generalization.

---

## 2. Configured Canonical Families and Synonyms

The registry manages pre-configured canonical clusters across major engineering disciplines:

| Canonical Skill | Category | Permitted Synonyms & Aliases |
| :--- | :--- | :--- |
| **Java** | Backend | `java 17`, `java 21`, `core java`, `j2ee`, `java ee` |
| **Spring Boot** | Framework | `springboot`, `spring-boot`, `spring boot 3` |
| **Spring Framework** | Framework | `spring`, `spring mvc`, `spring core` |
| **JavaScript** | Frontend | `js`, `ecmascript`, `es6`, `vanilla javascript` |
| **TypeScript** | Frontend | `ts`, `typescript 5` |
| **Python** | Language | `python3`, `python 3.11`, `python 3.12`, `py` |
| **Go** | Language | `golang`, `go lang`, `go-lang` |
| **Rust** | Language | `rustlang`, `rust-lang` |
| **C++** | Language | `cpp`, `c/c++` |
| **C#** | Language | `csharp`, `c#.net` |
| **.NET** | Framework | `dotnet`, `.net core`, `asp.net`, `asp.net core` |
| **Kubernetes** | DevOps | `k8s`, `kube`, `kubernetes cluster` |
| **Docker** | DevOps | `docker engine`, `docker compose`, `containerization` |
| **PostgreSQL** | Database | `postgres`, `pgsql`, `postgresql 15` |
| **MySQL** | Database | `mysql 8`, `mariadb` |
| **MongoDB** | Database | `mongo`, `nosql mongo` |
| **Redis** | In-Memory | `redis cache`, `redis sentinel` |
| **Apache Kafka** | Streaming | `kafka`, `kafka streams` |
| **AWS** | Cloud | `amazon web services`, `aws cloud` |
| **GCP** | Cloud | `google cloud`, `google cloud platform` |
| **Microsoft Azure** | Cloud | `azure`, `azure cloud` |

---

## 3. Related Skill Hierarchies

In addition to direct synonyms, the registry identifies **related technologies** within the same domain:
- `Java` relates to `Kotlin`, `JVM`, `Scala`
- `React` relates to `Next.js`, `Redux`
- `Angular` relates to `RxJS`, `NgRx`
- `Docker` relates to `Kubernetes`, `Containerd`

When a candidate possesses a related skill rather than an exact or synonym match, the engine assigns `PARTIAL` match status and matching method `RELATED_SKILL`, preventing false negatives while clearly identifying that an adjacent technology is present.

---

## 4. Inspection API

The registry exposes its canonical entries via `GET /api/v1/search/skill-matching/synonyms`:
- Allows the frontend and external tools to query active synonym clusters.
- Fully cached in memory; sub-millisecond retrieval with zero database I/O.
