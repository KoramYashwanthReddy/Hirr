# Module 33 — Frontend Super Admin Workflow Automation & Emergency Dashboard

## 1. User Interface Overview
The Workflow Automation console is located under:
`frontend/app/superadmin/workflow-automation/`
- `index.html`: Semantic HTML5 layout, metric summary cards, tab navigation, data tables, simulation view, and emergency modal.
- `workflow-automation.css`: Professional dashboard styling matching HirrApp Super Admin design guidelines.
- `workflow-automation.api.js`: Vanilla JS REST API client with JWT header management.
- `workflow-automation.js`: Reactive UI state controller handling tab switching, filter queries, lifecycle transitions, dry-run simulation, and kill switches.

## 2. Dashboard Sections & Workspaces

### 2.1 Metrics Summary Cards
- **Global Kill Switch:** Live badge (`DISENGAGED` in emerald or `ACTIVE` in crimson).
- **Published Workflows:** Total workflows in production execution.
- **Workflows in Approval:** Count of rules awaiting review.
- **Disabled Action Types:** Count of globally halted action types.
- **Side-Effect Isolation:** Fixed guarantee indicator (`100%`).

### 2.2 Tabs
1. **Workflow Directory:**
   - Table displaying workflow name, version, trigger, action, priority, lifecycle status badge (`DRAFT`, `VALIDATING`, `READY_FOR_APPROVAL`, `APPROVED`, `PUBLISHED`, `PAUSED`, `RETIRED`).
   - Action buttons: Dry-Run, Submit for Approval, Approve, Publish, Pause, Resume, and Edit.
2. **Rule Builder:**
   - Form for authoring or revising rules: Name, Description, Trigger Event Type, Action Type, Priority, Delay Minutes, Conditions JSON, and Action Config.
3. **Dry Run Simulation Sandbox:**
   - Workflow selector or ad-hoc event type picker.
   - Interactive JSON editor for simulated event payload.
   - Live evaluation output: Trigger Match, Conditions Match, Breakdown of every condition clause, and Simulated Side-Effects.
4. **Emergency Controls:**
   - **Tier 1:** Global Automation Kill Switch toggle.
   - **Tier 2:** Action-Type Safety Controls (individual toggle per ActionType).
   - Mandatory modal prompt requiring justification reason for every intervention.
5. **Emergency Audit Trail:**
   - Historical table tracking timestamp, control type, action, target, actor email, reason, and IP address.

## 3. Navigation Integration
Integrated into the Super Admin navigation bar in `frontend/app/superadmin/components/sidebar/sidebar.js`:
- Nav Item: `Workflow Rules & Kill Switch`
- Path: `/app/superadmin/workflow-automation/`
- Icon: Declarative workflow polygon

