# Glossary

| Term | Meaning |
|---|---|
| Candidate | A person seeking employment through the platform. |
| Company tenant | A company-scoped data and authorization boundary. |
| Core backend | The Spring Boot application rooted at `src/main/java`. |
| Edge gateway | The service that receives external API traffic and routes approved requests. |
| Internal service key | A secret shared by trusted service processes to authenticate internal calls. |
| JWT | A signed token used to carry authenticated identity claims. |
| Role workspace | A frontend area tailored to a user type such as recruiter or company owner. |
| Service reactor | The Maven multi-project build rooted at `services/pom.xml`. |
| Tenant isolation | The rule that a principal can access only data within their authorized company or user scope. |
| Webhook | An inbound HTTP event sent by an external provider and verified before processing. |
