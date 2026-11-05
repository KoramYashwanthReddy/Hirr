# Rate Limiting & Abuse Protection Report

## 1. Protection Vectors & Tiering

| Target Vector | Strategy | Limit | Scope |
|---|---|---|---|
| `/api/auth/login` | Sliding Window / Token Bucket | 5 requests / minute | Client IP |
| `/api/candidate/applications` | Fixed Window | 20 submissions / hour | Candidate User ID |
| `/api/recruitment/documents/upload` | Token Bucket | 10 uploads / minute | Authenticated User |
| Public Careers Endpoints | Leaky Bucket | 100 requests / minute | Client IP |

---

## 2. Enforcement Mechanism
Rate limiting is enforced at the API Gateway / Filter layer using Redis token buckets. When limits are exceeded, the API responds with `HTTP 429 Too Many Requests` with a `Retry-After` header.\n