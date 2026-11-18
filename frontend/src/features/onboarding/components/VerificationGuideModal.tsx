import React, { useEffect, useState } from 'react';
import { X, Compass, ShieldCheck, Lightbulb, ArrowRight, CheckCircle2 } from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';

interface GuideModalProps {
  isOpen: boolean; onClose: () => void;
  activeTab: VerificationTabKey; onNavigateTab: (tab: VerificationTabKey) => void;
}

interface StepItem { num: string; title: string; desc: string; targetTab?: VerificationTabKey; }
interface GuideEntry { pageTitle: string; purpose: string; steps: StepItem[]; }

const DEFAULT_GUIDE: GuideEntry = {
  pageTitle: 'Submitted Corporate Dossier',
  purpose: 'Central dashboard showing your submitted legal entity details, primary admin profile, and verification SLA.',
  steps: [
    { num: '01', title: 'Verify Primary Admin Credentials', desc: 'Ensure name, corporate email, and contact phone are accurate with 2FA active.' },
    { num: '02', title: 'Audit Legal Business Entity Data', desc: 'Verify CIN/Registration number, operating brand, and GSTIN/Tax ID in the dossier.' },
    { num: '03', title: 'Check Queued Workspace Seats', desc: 'Confirm recruiter/admin seat invitations queued for dispatch once approved.' },
    { num: '04', title: 'Monitor SLA Review Milestones', desc: 'Super Admins evaluate dossiers within < 48 hours. Workspace unlocks automatically upon approval.' },
  ],
};

const PAGE_STEPS: Record<string, GuideEntry> = {
  overview: DEFAULT_GUIDE,
  stages: {
    pageTitle: 'Live Statutory Workflow Stages',
    purpose: 'Track and complete the formal evaluation stages required for platform regulatory compliance.',
    steps: [
      { num: '01', title: 'Select Active Workflow Stage', desc: 'Click any active or in-progress stage pill in the horizontal stepper.' },
      { num: '02', title: 'Review Compliance Requirements', desc: 'Check requirements and optionally add contextual notes for reviewers.' },
      { num: '03', title: 'Attach Stage-Specific Evidence', desc: 'Upload required documentation matching the selected stage.' },
      { num: '04', title: 'Accept Statutory Declaration & Submit', desc: 'Check the accuracy confirmation box and click Submit for Review.' },
    ],
  },
  'company-info': {
    pageTitle: 'Company Profile & Entity Credentials',
    purpose: 'Official registered entity credentials evaluated against corporate compliance registries.',
    steps: [
      { num: '01', title: 'Cross-Check Official MCA Name', desc: 'Ensure the legal name matches your certificate of incorporation exactly.' },
      { num: '02', title: 'Validate CIN & Tax Identifier', desc: 'Confirm registration numbers and GSTIN are accurate without typos.' },
      { num: '03', title: 'Verify Address & Domain', desc: 'Check official website domain and registered physical headquarters office.' },
      { num: '04', title: 'Save Updates', desc: 'Click Save Company Details if any amendments were made.' },
    ],
  },
  documents: {
    pageTitle: 'Encrypted Evidence Vault',
    purpose: 'Secure repository for uploading statutory incorporation evidence and regulatory documents.',
    steps: [
      { num: '01', title: 'Choose Document Category', desc: 'Select Certificate of Incorporation, Tax Registration, GSTIN, PAN Card, etc.' },
      { num: '02', title: 'Select File (< 10 MB)', desc: 'Upload clear PDF, PNG, or JPG files. Files undergo automated malware scanning.' },
      { num: '03', title: 'Submit for Cryptographic Hashing', desc: 'Click Submit Document. Files are stamped with SHA-256 checksums.' },
      { num: '04', title: 'Track Review Status', desc: 'Monitor the status in the vault below (Pending Review, Verified, or Rejected).' },
    ],
  },
  corrections: {
    pageTitle: 'Reviewer Feedback & Clarifications',
    purpose: 'Specific questions, revisions, or supplementary evidence requested by compliance officers.',
    steps: [
      { num: '01', title: 'Review Flagged Items', desc: 'Check items marked with PENDING or CHANGES REQUESTED.' },
      { num: '02', title: 'Read Reviewer Feedback', desc: 'Inspect officer notes detailing the exact clarification or document required.' },
      { num: '03', title: 'Draft Clarification Response', desc: 'Click Provide Response, enter your explanation, and reference uploaded evidence.' },
      { num: '04', title: 'Send Response', desc: 'Submit response to re-queue your case for immediate officer re-check.' },
    ],
  },
  communication: {
    pageTitle: 'Compliance Communication Center',
    purpose: 'Direct, encrypted two-way messaging channel with assigned HirrApp compliance officers.',
    steps: [
      { num: '01', title: 'Open or Create Thread', desc: 'Select an existing conversation or click New Conversation with a topic subject.' },
      { num: '02', title: 'Draft Secure Message', desc: 'Type your question or clarification and choose message type.' },
      { num: '03', title: 'Optionally Link Evidence', desc: 'Select an uploaded vault document to reference in your message.' },
      { num: '04', title: 'Send to Compliance Desk', desc: 'Messages are logged with SOC 2 audit trails and delivered to compliance staff.' },
    ],
  },
  analytics: {
    pageTitle: 'Verification Analytics & SLA Telemetry',
    purpose: 'Audit log telemetry, turnaround metrics, and compliance queue turnaround insights.',
    steps: [
      { num: '01', title: 'Audit Turnaround SLA Health', desc: 'Check if your review turnaround is on track within the standard 48-hour window.' },
      { num: '02', title: 'Check Document Completeness', desc: 'Ensure all required evidence documents are verified.' },
      { num: '03', title: 'Export Audit Log (CSV)', desc: 'Click Export Cases to download a complete CSV report for legal records.' },
    ],
  },
  guide: {
    pageTitle: 'Complete Verification Roadmap',
    purpose: 'End-to-end guide to platform verification, statutory requirements, and workspace activation.',
    steps: [
      { num: '01', title: 'Corporate Registration Completed', desc: 'Administrator identity provisioned via work email OTP.' },
      { num: '02', title: 'Document Evidence Submission', desc: 'Upload Certificate of Incorporation and GSTIN/Tax proof in Evidence Vault.' },
      { num: '03', title: 'Compliance Officer Audit', desc: 'Reviewer evaluates evidence within < 48 hours SLA.' },
      { num: '04', title: 'Full Recruitment Workspace Unlock', desc: 'Once approved, job publishing and candidate pipeline access activate.' },
    ],
  },
};

const ROADMAP_STEPS = [
  { num: '01', title: 'Corporate Onboarding & Credentials', status: 'Completed', desc: 'Admin account created and primary email verified with cryptographic OTP.' },
  { num: '02', title: 'Legal Entity & Corporate Domain Review', status: 'In Progress', desc: 'Cross-checking official MCA company registry, registered brand, and corporate domain.' },
  { num: '03', title: 'Evidence Vault Submission', status: 'Action Required', desc: 'Upload Certificate of Incorporation, GSTIN/Tax Proof, and registered address document.' },
  { num: '04', title: 'Compliance Officer Audit & Clarifications', status: 'Upcoming', desc: 'HirrApp compliance officer evaluates documents within < 48 hours SLA window.' },
  { num: '05', title: 'Super Admin Final Approval & Workspace Unlock', status: 'Final Step', desc: 'Restricted mode lifts; job publishing, candidate pipelines, and seat invites activate.' },
];

export const VerificationGuideModal: React.FC<GuideModalProps> = ({
  isOpen,
  onClose,
  activeTab,
  onNavigateTab,
}) => {
  const [section, setSection] = useState<'current-page' | 'roadmap'>('current-page');

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    if (isOpen) {
      document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    }
    return () => {
      document.body.style.overflow = '';
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const currentGuide = PAGE_STEPS[activeTab] || DEFAULT_GUIDE;

  return (
    <div className="fixed inset-0 z-50 bg-zinc-950/40 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl border border-zinc-200 shadow-2xl max-w-2xl w-full max-h-[85vh] flex flex-col overflow-hidden animate-in fade-in-50 zoom-in-95 duration-150">
        <div className="p-5 border-b border-zinc-100 flex items-center justify-between gap-3 bg-zinc-50/50">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
              <Compass size={17} />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-bold text-zinc-950 font-display">Step-by-Step Verification Guide</h3>
                <span className="text-[10px] font-mono font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-700 border border-blue-200 uppercase">
                  {currentGuide.pageTitle}
                </span>
              </div>
              <p className="text-[11px] text-zinc-500">{currentGuide.purpose}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-zinc-400 hover:text-zinc-700 hover:bg-zinc-100 transition-colors cursor-pointer"
            title="Close guide"
          >
            <X size={16} />
          </button>
        </div>

        <div className="px-5 pt-3 border-b border-zinc-100 flex gap-4 text-xs bg-white">
          <button
            type="button"
            onClick={() => setSection('current-page')}
            className={`pb-2.5 font-bold border-b-2 cursor-pointer transition-colors ${
              section === 'current-page' ? 'border-blue-600 text-blue-600' : 'border-transparent text-zinc-500 hover:text-zinc-800'
            }`}
          >
            What To Do On This Page ({currentGuide.steps.length} Steps)
          </button>
          <button
            type="button"
            onClick={() => setSection('roadmap')}
            className={`pb-2.5 font-bold border-b-2 cursor-pointer transition-colors ${
              section === 'roadmap' ? 'border-blue-600 text-blue-600' : 'border-transparent text-zinc-500 hover:text-zinc-800'
            }`}
          >
            Complete 5-Step Verification Journey
          </button>
        </div>

        <div className="p-5 overflow-y-auto space-y-4 flex-1 text-xs">
          {section === 'current-page' ? (
            <div className="space-y-3">
              <div className="p-3 rounded-xl bg-blue-50/50 border border-blue-200 text-blue-900 flex items-start gap-2">
                <Lightbulb size={15} className="text-blue-600 shrink-0 mt-0.5" />
                <div className="text-[11px] leading-relaxed">
                  <strong>Instructions for {currentGuide.pageTitle}:</strong> Execute these steps in order to clear compliance checks without delays.
                </div>
              </div>

              <div className="space-y-2.5">
                {currentGuide.steps.map((st) => (
                  <div key={st.num} className="p-3.5 rounded-xl border border-zinc-200 bg-white hover:border-blue-200 transition-colors flex items-start gap-3">
                    <span className="w-7 h-7 rounded-lg bg-zinc-100 text-zinc-800 font-mono font-bold text-xs flex items-center justify-center shrink-0 border border-zinc-200">
                      {st.num}
                    </span>
                    <div className="flex-1 space-y-0.5">
                      <h4 className="font-bold text-zinc-900 text-xs">{st.title}</h4>
                      <p className="text-[11px] text-zinc-600 leading-relaxed">{st.desc}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          ) : (
            <div className="space-y-3">
              <div className="p-3 rounded-xl bg-emerald-50/50 border border-emerald-200 text-emerald-900 flex items-start gap-2">
                <ShieldCheck size={16} className="text-emerald-600 shrink-0 mt-0.5" />
                <div className="text-[11px] leading-relaxed">
                  <strong>Standard SLA &lt; 48 Hours:</strong> Super Admins verify statutory credentials and domain ownership before unlocking full recruitment features.
                </div>
              </div>

              {ROADMAP_STEPS.map((st) => (
                <div key={st.num} className="p-3.5 rounded-xl border border-zinc-200 bg-white flex items-start gap-3">
                  <span className="w-7 h-7 rounded-lg bg-blue-50 text-blue-700 font-mono font-bold text-xs flex items-center justify-center shrink-0 border border-blue-200">
                    {st.num}
                  </span>
                  <div className="flex-1 space-y-0.5">
                    <div className="flex items-center gap-2">
                      <h4 className="font-bold text-zinc-900 text-xs">{st.title}</h4>
                      <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full border ${
                        st.status === 'Completed' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : st.status === 'In Progress' ? 'bg-blue-50 text-blue-700 border-blue-200' : st.status === 'Action Required' ? 'bg-amber-50 text-amber-700 border-amber-200' : 'bg-zinc-50 text-zinc-600 border-zinc-200'
                      }`}>
                        {st.status}
                      </span>
                    </div>
                    <p className="text-[11px] text-zinc-600 leading-relaxed">{st.desc}</p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="p-4 bg-zinc-50 border-t border-zinc-100 flex items-center justify-between text-xs">
          <span className="text-[11px] text-zinc-500 font-medium">HirrApp Enterprise Compliance &bull; SOC 2 Type II</span>
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-zinc-900 hover:bg-zinc-800 text-white font-bold text-xs transition-colors cursor-pointer"
          >
            Got It, Proceed
          </button>
        </div>
      </div>
    </div>
  );
};
