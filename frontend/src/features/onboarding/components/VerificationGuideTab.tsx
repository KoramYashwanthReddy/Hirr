import React from 'react';
import {
  BookOpen,
  CheckCircle2,
  Clock,
  ArrowRight,
  ShieldCheck,
  FileText,
  Building,
  FolderOpen,
  AlertTriangle,
  MessageSquare,
  BarChart3,
  Lock,
  Sparkles,
  Compass,
} from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';

interface GuideTabProps {
  onNavigateTab: (tab: VerificationTabKey) => void;
}

const STEPS = [
  {
    step: '01',
    title: 'Corporate Onboarding & Credentials',
    status: 'Completed',
    desc: 'Primary admin identity verified via corporate work email OTP. Foundational account created.',
    action: 'Review your administrator details in the Submitted Dossier tab.',
  },
  {
    step: '02',
    title: 'Legal Entity & Corporate Domain Review',
    status: 'In Progress',
    desc: 'Automated cross-check against company domain registry and Ministry of Corporate Affairs / MCA records.',
    action: 'Confirm entity name, CIN, and GSTIN match official tax records in Company Profile.',
  },
  {
    step: '03',
    title: 'Evidence Vault Submission',
    status: 'Action Required',
    desc: 'Upload official encrypted copies of incorporation certificates, GSTIN, PAN card, and address proof.',
    action: 'Go to Evidence Vault and upload PDF/PNG documents (up to 10 MB per file).',
  },
  {
    step: '04',
    title: 'Compliance Officer Evaluation & Revisions',
    status: 'Upcoming',
    desc: 'HirrApp compliance officers audit documents within < 48 hours. If questions arise, feedback is posted.',
    action: 'Monitor Reviewer Feedback and Communications for any clarification requests.',
  },
  {
    step: '05',
    title: 'Super Admin Final Approval & Workspace Unlock',
    status: 'Final Gate',
    desc: 'Upon verification approval, restricted mode lifts. All talent pipeline features unlock automatically.',
    action: 'Job requisitions, recruiter seat invitations, and candidate pipeline activate.',
  },
];

const PAGES_GUIDE: {
  tab: VerificationTabKey;
  title: string;
  icon: React.ElementType;
  purpose: string;
  whatToDo: string;
}[] = [
  {
    tab: 'overview',
    title: 'Submitted Dossier',
    icon: FileText,
    purpose: 'Central dashboard showing your submitted legal dossier, governance seats, and SLA milestone timeline.',
    whatToDo: 'Review registration data for accuracy and check overall verification completion telemetry.',
  },
  {
    tab: 'stages',
    title: 'Workflow Stages',
    icon: Building,
    purpose: 'Step-by-step statutory progress tracker across all formal evaluation stages.',
    whatToDo: 'Select your active stage, submit optional notes, attach stage-specific evidence, and accept declarations.',
  },
  {
    tab: 'company-info',
    title: 'Company Profile',
    icon: Building,
    purpose: 'Official registered entity credentials evaluated against corporate compliance registries.',
    whatToDo: 'Ensure CIN, GSTIN, legal name, registered address, and brand information are 100% up-to-date.',
  },
  {
    tab: 'documents',
    title: 'Evidence Vault',
    icon: FolderOpen,
    purpose: 'Encrypted document repository for submitting official corporate verification evidence.',
    whatToDo: 'Select category (Incorporation, GSTIN, PAN, Address Proof), choose file, and submit for officer review.',
  },
  {
    tab: 'corrections',
    title: 'Reviewer Feedback',
    icon: AlertTriangle,
    purpose: 'Specific questions, revisions, or supplementary evidence requests flagged by compliance officers.',
    whatToDo: 'If any items are pending, click "Provide Response", type your clarification, and submit.',
  },
  {
    tab: 'communication',
    title: 'Communications',
    icon: MessageSquare,
    purpose: 'Direct, encrypted 2-way messaging channel with assigned HirrApp compliance officers.',
    whatToDo: 'Start a new conversation or respond to open threads regarding your verification evaluation.',
  },
  {
    tab: 'analytics',
    title: 'Telemetry & SLA',
    icon: BarChart3,
    purpose: 'Audit log telemetry, turnaround metrics, and compliance queue turnaround insights.',
    whatToDo: 'Monitor SLA compliance health (< 48 hours standard) or export audit reports for company records.',
  },
];

export const VerificationGuideTab: React.FC<GuideTabProps> = ({ onNavigateTab }) => {
  return (
    <div className="space-y-6">
      {/* Hero Guidance Banner */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-3">
        <div className="flex items-center gap-2">
          <span className="text-[10px] font-bold tracking-widest px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 uppercase font-mono">
            COMPREHENSIVE ONBOARDING GUIDE
          </span>
          <span className="text-xs text-zinc-500 flex items-center gap-1 font-medium">
            <ShieldCheck size={13} className="text-emerald-600" />
            <span>SOC 2 Type II Enterprise Standard</span>
          </span>
        </div>
        <h2 className="text-xl font-bold font-display tracking-tight text-zinc-950 flex items-center gap-2">
          <BookOpen className="w-5 h-5 text-blue-600" />
          <span>HirrApp Workspace Verification Guide</span>
        </h2>
        <p className="text-xs text-zinc-600 leading-relaxed max-w-3xl">
          Welcome to the HirrApp Organization Verification Center. To protect candidates and maintain platform trust, all corporate workspaces undergo statutory entity validation before hiring features unlock. Follow this guide to complete verification in under 48 hours.
        </p>
      </div>

      {/* 5-Step Verification Journey */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-4">
        <div className="border-b border-zinc-100 pb-3">
          <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Step-by-Step Roadmap</span>
          <h3 className="text-base font-bold text-zinc-900 font-display flex items-center gap-2">
            <Sparkles size={16} className="text-blue-600" />
            <span>The 5-Step Verification Journey</span>
          </h3>
          <p className="text-xs text-zinc-500">How your organization advances from initial registration to full workspace activation.</p>
        </div>

        <div className="space-y-3">
          {STEPS.map((s, idx) => (
            <div key={s.step} className="p-4 rounded-xl border border-zinc-200 bg-zinc-50/50 flex flex-col sm:flex-row items-start gap-4 text-xs">
              <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 flex items-center justify-center font-mono font-bold text-sm shrink-0">
                {s.step}
              </div>
              <div className="flex-1 space-y-1">
                <div className="flex items-center gap-2 flex-wrap">
                  <h4 className="font-bold text-zinc-950 text-sm">{s.title}</h4>
                  <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                    idx === 0 ? 'bg-emerald-50 text-emerald-700 border border-emerald-200' :
                    idx === 1 || idx === 2 ? 'bg-blue-50 text-blue-700 border border-blue-200' :
                    'bg-zinc-100 text-zinc-600 border border-zinc-200'
                  }`}>
                    {s.status}
                  </span>
                </div>
                <p className="text-zinc-600 leading-relaxed text-[11px]">{s.desc}</p>
                <div className="p-2 rounded-lg bg-white border border-zinc-200 text-[11px] text-zinc-700 mt-1">
                  <strong className="text-blue-700">Action: </strong>{s.action}
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Directory of Pages / Tabs */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-4">
        <div className="border-b border-zinc-100 pb-3">
          <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Workspace Navigation Directory</span>
          <h3 className="text-base font-bold text-zinc-900 font-display flex items-center gap-2">
            <Compass className="w-4 h-4 text-blue-600" />
            <span>What Each Page Is For &amp; What You Need To Do</span>
          </h3>
          <p className="text-xs text-zinc-500">Quick guide to all 7 sections available in the compliance workspace.</p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {PAGES_GUIDE.map((p) => {
            const Icon = p.icon;
            return (
              <div key={p.tab} className="p-4 rounded-xl border border-zinc-200 bg-white hover:border-blue-300 transition-colors space-y-3 flex flex-col justify-between text-xs">
                <div className="space-y-2">
                  <div className="flex items-center gap-2 font-bold text-zinc-950">
                    <div className="w-7 h-7 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                      <Icon size={14} />
                    </div>
                    <span>{p.title}</span>
                  </div>
                  <div>
                    <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-400 block">Purpose</span>
                    <p className="text-zinc-600 text-[11px] leading-relaxed">{p.purpose}</p>
                  </div>
                  <div>
                    <span className="text-[10px] font-bold uppercase tracking-wider text-blue-700 block">What You Need To Do</span>
                    <p className="text-zinc-700 text-[11px] leading-relaxed font-medium">{p.whatToDo}</p>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() => onNavigateTab(p.tab)}
                  className="inline-flex items-center gap-1.5 text-xs font-bold text-blue-600 hover:text-blue-800 transition-colors pt-2 border-t border-zinc-100 cursor-pointer"
                >
                  <span>Open {p.title}</span>
                  <ArrowRight size={13} />
                </button>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
