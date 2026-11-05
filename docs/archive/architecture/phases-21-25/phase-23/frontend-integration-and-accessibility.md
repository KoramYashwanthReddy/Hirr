# Module 23 — Frontend Integration, UI Components, and Accessibility

## 1. UI Page Architecture

The user notification experience is divided between two complementary views:

1. **Notification Inbox (`/user/notifications`)**:
   - `notifications.html`: Feed container, category chips, status selector (`All`, `Unread`, `Read`), "Mark all as read" button, unread count pill, and inline quick-delivery controls.
   - `notifications.js`: Controller managing asynchronous fetching, pagination cursors, dynamic DOM rendering, mark-as-read/unread toggling, and real-time badge updates.
   - `notifications.api.js`: Thin, typed API client wrapper using standard `fetch` with JWT bearer authorization.
2. **User Settings (`/user/settings`)**:
   - `settings.html`: Dedicated card for "Delivery, Quiet Hours & Digest" preferences with timezone selector, time pickers (`HH:mm`), and digest frequency selector (`Daily`, `Weekly`).
   - `settings.js`: Data-binding logic persisting changes to `/api/v1/notifications/preferences`.

---

## 2. Interactive States & Session Synchronization

- **Mark Read / Unread Toggle**:
  Each notification item displays an interactive state button (`Mark read` or `Mark unread`). Clicking triggers a PATCH request; upon successful response, the DOM updates immediately, toggling the `.unread` CSS class and decrementing/incrementing the authoritative unread counter badge.
- **Server-Side Filtering**:
  Filter chips trigger fresh queries with server-side pagination to ensure large histories are not loaded entirely into client memory.
- **Cross-Session/Tab Broadcast**:
  State changes dispatch custom `window` events (`hyrrapp:notification-read`, `hyrrapp:unread-count-changed`) allowing concurrent browser tabs and header widgets to reflect consistent unread numbers.

---

## 3. Accessibility (WCAG 2.1 AA) Compliance

- Semantic HTML tags (`<main>`, `<article>`, `<button>`, `<nav>`) are used throughout.
- All interactive buttons have descriptive `aria-label` attributes (e.g., `aria-label="Mark notification as unread"`).
- Filter chips implement `role="tab"` and `aria-selected` attributes.
- Keyboard navigation (Tab, Shift+Tab, Enter, Space) is fully supported across all cards and action buttons.
- High-contrast visual focus rings (`:focus-visible`) and distinct text contrast ratios (minimum 4.5:1) are maintained across light and dark themes.

