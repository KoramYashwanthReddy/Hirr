# PROFILE SERVICE API CONTRACT SPECIFICATION

**Service:** `hyrrapp-profile-service`
**Base Paths:** `/api/profile`, `/api/v1/profile`, `/internal/v1/profile`

---

## 1. Public & Authenticated Client Endpoints

| Method | Path | Authentication | Authorization | Description |
|:---|:---|:---|:---|:---|
| `GET` | `/api/profile` | Bearer JWT | Authenticated User | Get authenticated user's complete profile |
| `GET` | `/api/profile/completion` | Bearer JWT | Authenticated User | Get profile completion score and recommendations |
| `GET` | `/api/profile/{userId}` | Optional / Bearer JWT | Public or Owner | View candidate profile (enforces privacy flag) |
| `PUT` | `/api/profile/header-intro` | Bearer JWT | Authenticated User | Update introductory header details |
| `PUT` | `/api/profile/about` | Bearer JWT | Authenticated User | Update professional summary / bio |
| `PUT` | `/api/profile/contact-info` | Bearer JWT | Authenticated User | Update contact information |
| `PUT` | `/api/profile/visibility` | Bearer JWT | Authenticated User | Update profile public visibility flag |
| `GET` | `/api/profile/experiences` | Bearer JWT | Authenticated User | List authenticated user's work experiences |
| `POST` | `/api/profile/experiences` | Bearer JWT | Authenticated User | Add new work experience entry |
| `PUT` | `/api/profile/experiences/{id}`| Bearer JWT | Resource Owner | Update existing work experience entry |
| `DELETE`| `/api/profile/experiences/{id}`| Bearer JWT | Resource Owner | Delete work experience entry |
| `GET` | `/api/profile/educations` | Bearer JWT | Authenticated User | List authenticated user's education history |
| `POST` | `/api/profile/educations` | Bearer JWT | Authenticated User | Add new education history entry |
| `PUT` | `/api/profile/educations/{id}` | Bearer JWT | Resource Owner | Update existing education history entry |
| `DELETE`| `/api/profile/educations/{id}` | Bearer JWT | Resource Owner | Delete education history entry |
| `GET` | `/api/profile/skills` | Bearer JWT | Authenticated User | List candidate skills |
| `POST` | `/api/profile/skills` | Bearer JWT | Authenticated User | Add or update candidate skill |
| `DELETE`| `/api/profile/skills/{id}` | Bearer JWT | Resource Owner | Delete candidate skill |
| `GET` | `/api/profile/preferences` | Bearer JWT | Authenticated User | Get career and job search preferences |
| `PUT` | `/api/profile/preferences` | Bearer JWT | Authenticated User | Update career and job search preferences |

---

## 2. Internal Service-to-Service Endpoints

| Method | Path | Required Headers | Description |
|:---|:---|:---|:---|
| `GET` | `/internal/v1/profile/users/{userId}` | `X-Internal-Service-Key`, `X-Caller-Service` | Get candidate profile snapshot for jobs/applications |
| `GET` | `/internal/v1/profile/users/{userId}/skills` | `X-Internal-Service-Key`, `X-Caller-Service` | Get candidate skills for matching & recommendations |
| `POST` | `/internal/v1/profile/users/{userId}/init` | `X-Internal-Service-Key`, `X-Caller-Service` | Initialize new candidate profile upon registration |\n