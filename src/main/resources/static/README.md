# hyrrapp Public Landing Page

Enterprise static landing page for **hyrrapp â€” Smart Job Application Management System**.

## Tech Stack
- **HTML5** (Semantic structure, ARIA accessibility)
- **CSS3** (CSS custom properties, CSS Grid, Flexbox, media queries, animations)
- **Vanilla JavaScript** (ES Modules, Fetch API)

Strictly zero external dependencies or frameworks (No React, Vue, Angular, Tailwind, Bootstrap, jQuery, npm, or build tools).

## Architecture & Backend Integration
- Communicates directly with the hyrrapp Spring Boot backend (`http://localhost:8080`).
- Integrates with actual backend authentication APIs:
  - `POST /api/auth/login`
  - `POST /api/auth/register`
  - `GET /api/auth/me`
- Centralized configuration in `js/config.js`.

## How to Run Locally
Run any standard HTTP static file server pointing to the `hyrrapp-frontend` directory.

### Using Python 3:
```bash
cd hyrrapp-frontend
python -m http.server 3000
```
Then open `http://localhost:3000` in your web browser.

### CORS Requirement
Ensure the backend `CORS_ALLOWED_ORIGINS` includes your static server URL (e.g., `http://localhost:3000`), or run the frontend on a origin permitted by `SecurityConfig.java`.