# Application role catalog

## Canonical global roles

Source: `src/main/java/com/hyrrapp/modules/auth/entity/Role.java`.

| ID | Role | Scope evidence |
|---|---|---|
| ROLE-0001 | USER | Global auth enum |
| ROLE-0002 | ADMIN | Global auth enum |
| ROLE-0003 | SUPER_ADMIN | Global auth enum |
| ROLE-0004 | MODERATOR | Global auth enum |
| ROLE-0005 | COMPANY_OWNER | Global auth enum; company role also exists |
| ROLE-0006 | COMPANY_ADMIN | Global auth enum; company role also exists |
| ROLE-0007 | RECRUITER | Global auth enum; company role also exists |
| ROLE-0008 | HIRING_MANAGER | Global auth enum; company role also exists |
| ROLE-0009 | INTERVIEWER | Global auth enum; company role also exists |
| ROLE-0010 | SUPPORT_AGENT | Global auth enum; support role also exists |
| ROLE-0011 | SUPPORT_SPECIALIST | Global auth enum; support role also exists |
| ROLE-0012 | SUPPORT_LEAD | Global auth enum; support role also exists |
| ROLE-0013 | SUPPORT_TEAM_LEAD | Global auth enum; support role also exists |
| ROLE-0014 | SUPPORT_MANAGER | Global auth enum; support role also exists |
| ROLE-0015 | SUPPORT_ADMIN | Global auth enum; support role also exists |
| ROLE-0016 | SUPPORT_AUDITOR | Global auth enum; support role also exists |
| ROLE-0017 | SUPPORT_QUALITY_AUDITOR | Global auth enum; support role also exists |
| ROLE-0018 | TECHNICAL_SUPPORT_SPECIALIST | Global auth enum; support role also exists |
| ROLE-0019 | BILLING_SUPPORT_SPECIALIST | Global auth enum; support role also exists |
| ROLE-0020 | TRUST_SAFETY_SPECIALIST | Global auth enum; support role also exists |
| ROLE-0021 | ESCALATION_MANAGER | Global auth enum; support role also exists |
| ROLE-0022 | CUSTOMER_SUCCESS_MANAGER | Global auth enum; support role also exists |

`CompanyRole` contains five company-scoped values. `SupportRole` contains the thirteen specialized support values. These are additional role models, not extra entries in the global enum. Annotation strings outside these enums are listed in module authorization inventories and remain unmapped until identity provisioning is traced.

## Enforcement

The global security filter chain, controller/method annotations, and custom authorization beans all affect access. Module-specific role folders document literal controller annotation references only. They do not claim complete feature-role or module-role permissions. Cross-resource ownership and tenant membership require dedicated verification.
