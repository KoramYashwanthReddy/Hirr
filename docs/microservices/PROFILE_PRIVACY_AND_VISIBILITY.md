# PROFILE PRIVACY & VISIBILITY SPECIFICATION

**Service:** `hyrrapp-profile-service`

---

## 1. Visibility Matrix

| Visibility Setting | Authenticated Owner | Recruiter / Other Users | Anonymous Caller |
|:---|:---|:---|:---|
| `publicVisibility = true` | Full Read & Write | Full Read | Read (public fields only) |
| `publicVisibility = false`| Full Read & Write | **BLOCKED (401 / 403)** | **BLOCKED (401 / 403)** |

---

## 2. Resource-Level Authorization & Anti-Tampering

1. **Owner-Only Edits:** All mutations (`PUT /api/profile/header-intro`, `PUT /api/profile/about`, etc.) operate solely against `principal.getUserId()`. Callers cannot specify or spoof a target user ID.
2. **Sub-Resource Ownership:** Experience, education, skill, project, and certification modifications verify `findByIdAndUserId(id, principal.getUserId())`. Any attempt to edit or delete another user's section yields an immediate `404 Not Found` or `403 Forbidden`.\n