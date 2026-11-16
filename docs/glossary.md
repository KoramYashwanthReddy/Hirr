# Glossary

| Term | Meaning in this repository |
|---|---|
| HirrApp / HyrrApp | Product naming; Java root package and entry point use `hyrrapp` / `HyrrAppApplication`. |
| Module | A top-level package under `com.hyrrapp.modules`; not necessarily an independently deployable service. |
| Feature | A user or operator capability evidenced by controllers, frontend routes or workflow code. |
| Company role | A company-scoped value in `CompanyRole`, distinct from global auth `Role`. |
| Support role | Support-specific authorization vocabulary represented by `SupportRole` and global role values. |
| Manual SQL | SQL files under `src/main/resources/db/manual`; presence does not establish automatic execution. |
| NOT_RUN | Validation command was not executed during this audit. |
