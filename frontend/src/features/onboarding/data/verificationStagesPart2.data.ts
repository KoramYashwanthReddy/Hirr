import { StageDataModel, StageContext } from './verificationStages.types';

export function getStagesPart2(ctx: StageContext): Record<string, StageDataModel> {
  const { adminName, adminEmail, adminPhone, location } = ctx;

  return {
    stage4: {
      stageId: 'stage4',
      canonicalKey: 'PRIMARY_SIGNATORY',
      stageNumber: 4,
      name: 'Primary Signatory & Governance Identity',
      shortName: '04 Signatory',
      category: 'Governance & Authority',
      description: 'Attests the designated primary workspace administrator authority, corporate governance role, board resolution / power of attorney, and cryptographic 2FA.',
      status: 'COMPLETED',
      statusLabel: 'Cleared & Authenticated',
      slaText: 'Completed',
      reviewerName: 'HirrApp Platform Governance',
      reviewerRole: 'Executive Attestation Engine',
      reviewedAt: 'Nov 17, 2026 • 15:10 UTC',
      reviewDecision: 'APPROVED',
      reviewNotes: 'Primary signatory credentials confirmed. Work email domain ownership verified with cryptographic OTP. Master enterprise administration role established.',
      filledData: {
        adminName: { label: 'Primary Workspace Administrator', value: adminName, badge: 'Company Owner' },
        adminAuthority: { label: 'Platform Statutory Authority', value: 'Master Administrator / Primary Officer' },
        adminEmail: { label: 'Corporate Work Email', value: adminEmail, badge: 'Email Verified' },
        adminPhone: { label: 'Authorized Contact Phone', value: adminPhone },
        twoFactor: { label: 'Multi-Factor Authentication (2FA)', value: 'Enabled & Cryptographically Enforced' },
        governanceRole: { label: 'Corporate Authority Scope', value: 'Full Governance & Financial Contracting Officer' },
      },
      attachedDocuments: [
        { id: 'doc-4', name: 'Board_Resolution_Designated_Signatory.pdf', type: 'BOARD_RESOLUTION', size: '1.2 MB', status: 'VERIFIED', uploadedAt: 'Nov 17, 2026' },
      ],
      history: [
        { id: 'h4-1', timestamp: 'Nov 17, 2026 • 12:05 UTC', actor: 'Koram Reddy (Applicant)', action: 'Admin Identity Authenticated', note: 'Email OTP confirmed.' },
        { id: 'h4-2', timestamp: 'Nov 17, 2026 • 15:10 UTC', actor: 'Platform Governance Engine', action: 'Signatory Authority Cleared', note: 'Master admin credentials validated against corporate domain.', badge: 'APPROVED' },
      ],
    },
    stage5: {
      stageId: 'stage5',
      canonicalKey: 'BUSINESS_PREMISES',
      stageNumber: 5,
      name: 'Registered Operating Premises & Facility Proof',
      shortName: '05 Premises Proof',
      category: 'Physical Presence',
      description: 'Confirms registered headquarters physical office location, utility/lease agreements, and geographic jurisdictional nexus matching incorporation filing.',
      status: 'UNDER_REVIEW',
      statusLabel: 'Inspection In Progress',
      slaText: 'SLA: < 24 Hours',
      reviewerName: 'Physical & Geo-Compliance Team',
      reviewerRole: 'Premises Verification Unit',
      reviewedAt: 'Nov 18, 2026 • 03:00 UTC',
      reviewDecision: 'UNDER_REVIEW',
      reviewNotes: 'Commercial lease agreement under inspection. Address matches corporate MCA registration location.',
      filledData: {
        hqLocation: { label: 'Headquarters Jurisdiction', value: location },
        physicalAddress: { label: 'Registered Operating Address', value: 'HiTech City, Madhapur, Hyderabad, Telangana 500081, India' },
        workspaceSeats: { label: 'Initial Recruiter Seats Queued', value: '1 Seat Queued (Auto-activates on verification)' },
        termsPolicy: { label: 'Master Subscription Terms', value: 'Accepted & cryptographically timestamped on filing' },
        auditStandard: { label: 'Audited Tenant Framework', value: 'SOC 2 Type II Audited Tenant • ISO 27001 Certified' },
      },
      attachedDocuments: [
        { id: 'doc-5', name: 'Registered_Office_Lease_Agreement.pdf', type: 'PROOF_OF_BUSINESS_ADDRESS', size: '3.1 MB', status: 'UNDER_REVIEW', uploadedAt: 'Nov 17, 2026' },
      ],
      history: [
        { id: 'h5-1', timestamp: 'Nov 17, 2026 • 12:15 UTC', actor: 'Koram Reddy (Applicant)', action: 'Premises Documentation Submitted', note: 'Commercial lease submitted.' },
        { id: 'h5-2', timestamp: 'Nov 18, 2026 • 03:00 UTC', actor: 'Physical Evidence Unit', action: 'Address Inspection Initiated', note: 'Cross-checking with postal & utility records.' },
      ],
    },
    stage6: {
      stageId: 'stage6',
      canonicalKey: 'FINAL_REVIEW',
      stageNumber: 6,
      name: 'Super Admin Final Approval & Commercial License',
      shortName: '06 Commercial License',
      category: 'Platform Activation',
      description: 'Final executive clearance authority. Unlocks corporate recruitment pipeline, job requisition broadcasting, candidate search telemetry, and official commercial license.',
      status: 'PENDING',
      statusLabel: 'Pending Prior Clearances',
      slaText: 'Estimated: < 48h',
      reviewerName: 'HirrApp Super Admin Adjudication Board',
      reviewerRole: 'Executive Platform Governance',
      reviewedAt: 'Pending Completion of Stages 2, 3 & 5',
      reviewDecision: 'PENDING',
      reviewNotes: 'Final platform activation is queued. Once outstanding document modifications in Stage 2 and address audit in Stage 5 are completed, commercial platform license will be provisioned immediately.',
      filledData: {
        caseNumber: { label: 'Platform Compliance Case Reference', value: 'CASE-470440', badge: 'Active Dossier' },
        commercialLicense: { label: 'Commercial Platform License Key', value: 'HIRR-LIC-2026-470440 (Provisioned upon signoff)' },
        overallProgress: { label: 'Workflow Stages Progress', value: 'Stage 2 of 6 Completed (43% Overall)' },
        slaTurnaround: { label: 'Decision SLA Guarantee', value: 'Within 48 Hours • Decision On Track' },
        unlockedCapabilities: { label: 'Unlocked Telemetry Capabilities', value: 'Job Requisitions, Recruiter Seats, Candidate Pipeline, AI Talent Matching' },
      },
      history: [
        { id: 'h6-1', timestamp: 'Nov 17, 2026 • 12:00 UTC', actor: 'System Governance', action: 'Case CASE-470440 Opened', note: 'Compliance tracking lifecycle initiated.' },
        { id: 'h6-2', timestamp: 'Nov 17, 2026 • 12:16 UTC', actor: 'System Governance', action: 'SLA Clock Started', note: 'Target decision turnaround benchmark: < 48 Hours.' },
      ],
    },
  };
}
