# Module 28: Candidate, Recruiter & Interview Communication Management
## Frontend Integration Report

### 1. Recruiter Workspace Integration

#### Strict Four-Primary-File Compliance
The recruiter communications workspace in `src/main/resources/static/app/recruiter/communications/` adheres to HirrApp's architectural four-primary-file rule:
1. `communications.html`: Responsive chat and conversation workspace layout.
2. `communications.css`: Styling for conversation cards, message bubbles, status indicators, and compose input.
3. `communications.js`: Workspace controller managing message rendering, thread selection, and message dispatch.
4. `communications.api.js`: Unified API adapter connecting both legacy conversation endpoints and Module 28 enterprise methods.

#### Production API Adapter Capabilities
`communications.api.js` exposes:
- `getConversations()`: Fetches communications grouped into active conversations.
- `sendMessage(convId, text)`: Sends conversational replies.
- `sendRecruitmentCommunication(payload)`: Direct Module 28 multi-channel template dispatcher.
- `getApplicationCommunications(applicationId)`: Retrieves thread history for an application.
- `getCandidateCommunications(candidateId)`: Retrieves thread history for a candidate.
- `getCommunicationById(communicationId)`: Retrieves full message details.
- `resendCommunication(communicationId)`: Triggers explicit recruiter resend.
- `getDeliveryAttempts(communicationId)`: Retrieves delivery attempt audit records.
- `getTemplates(category)`: Retrieves available message templates.
- `previewTemplate(payload)`: Live interactive preview of variable rendering.

---

### 2. Candidate Portal Integration

#### Candidate API Adapter (`candidate-communications.api.js`)
Located in `src/main/resources/static/app/user/candidate-communications.api.js`, this pure Vanilla JavaScript adapter connects candidate web components to backend communication services without external framework dependencies:
- `CandidateCommunicationsApi.getMyCommunications()`: Retrieves candidate message history.
- `CandidateCommunicationsApi.markAsRead(communicationId)`: Acknowledges message receipt.
- `CandidateCommunicationsApi.reply(communicationId, message)`: Submits candidate replies to recruiter threads.

---

### 3. Pure Vanilla JS Standards
- **Zero build dependencies**: Runs natively in modern browsers without Babel, Webpack, or npm build steps.
- **Resilient auth headers**: Automatically pulls JWT bearer tokens from `localStorage` or `sessionStorage`.
- **Global export**: Mounts safely to `window.RecruiterCommunicationsApi` and `window.CandidateCommunicationsApi` for cross-page compatibility.

