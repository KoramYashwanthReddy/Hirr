# IDENTITY SERVICE API CONTRACTS REGISTRY

**Version:** 1.0.0
**Service:** `hyrrapp-identity-service`
**Module:** 27 of 50

---

## 1. Public Authentication Endpoints

### 1.1 User Registration
- **Method:** `POST`
- **Path:** `/api/auth/register`
- **Authentication:** None (Public)
- **Request Body:**
```json
{
  "email": "candidate@example.com",
  "password": "Password123!",
  "firstName": "Jane",
  "lastName": "Doe"
}
```
- **Response (201 Created):**
```json
{
  "success": true,
  "message": "User registered successfully",
  "data": {
    "id": 101,
    "name": "Jane Doe",
    "firstName": "Jane",
    "lastName": "Doe",
    "email": "candidate@example.com",
    "role": "USER",
    "active": true,
    "status": "ACTIVE"
  }
}
```

---

### 1.2 User Login
- **Method:** `POST`
- **Path:** `/api/auth/login`
- **Authentication:** None (Public)
- **Request Body:**
```json
{
  "email": "candidate@example.com",
  "password": "Password123!"
}
```
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "User authenticated successfully",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "refreshToken": "7c9e6679f2254e20b5f106f3630f5763...",
    "expiresIn": 86400000,
    "user": {
      "id": 101,
      "name": "Jane Doe",
      "email": "candidate@example.com",
      "role": "USER"
    }
  }
}
```

---

### 1.3 Refresh Token Rotation
- **Method:** `POST`
- **Path:** `/api/auth/refresh`
- **Authentication:** None (Public with Valid Refresh Secret)
- **Request Body:**
```json
{
  "refreshToken": "7c9e6679f2254e20b5f106f3630f5763..."
}
```
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "Token refreshed successfully",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "refreshToken": "9a8b7c6d5e4f3a2b1c0d...",
    "expiresIn": 86400000,
    "user": {
      "id": 101,
      "email": "candidate@example.com",
      "role": "USER"
    }
  }
}
```

---

### 1.4 Password Reset Request
- **Method:** `POST`
- **Path:** `/api/auth/forgot-password`
- **Request Body:**
```json
{
  "email": "candidate@example.com"
}
```
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "If an account exists for candidate@example.com, a password reset link has been sent.",
  "data": {
    "email": "candidate@example.com",
    "resetToken": "uuid-token"
  }
}
```

---

### 1.5 Password Reset Confirmation
- **Method:** `POST`
- **Path:** `/api/auth/reset-password`
- **Request Body:**
```json
{
  "email": "candidate@example.com",
  "token": "uuid-token",
  "newPassword": "NewSuperSecretPassword456!"
}
```
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "Password has been reset successfully",
  "data": null
}
```

---

## 2. Internal Service-to-Service Endpoints

### 2.1 Internal User Principal Lookup by ID
- **Method:** `GET`
- **Path:** `/internal/v1/identity/users/{id}`
- **Security:** `X-Internal-Service-Key` header + Allowlisted `X-Caller-Service`
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "User principal retrieved",
  "data": {
    "userId": 101,
    "email": "candidate@example.com",
    "roles": ["USER"],
    "permissions": []
  }
}
```

---

### 2.2 Internal Token Verification
- **Method:** `POST`
- **Path:** `/internal/v1/identity/verify-token`
- **Security:** `X-Internal-Service-Key` header + Allowlisted `X-Caller-Service`
- **Request Body:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9..."
}
```
- **Response (200 OK):**
```json
{
  "success": true,
  "message": "Token verified successfully",
  "data": {
    "userId": 101,
    "email": "candidate@example.com",
    "roles": ["USER"],
    "permissions": []
  }
}
```\n