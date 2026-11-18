import React from 'react';
import { ArrowRight, Loader2, Sparkles } from 'lucide-react';
import { WelcomeRoleCard } from '../components/WelcomeRoleCard';
import { WelcomePreferences } from '../components/WelcomePreferences';
import { WelcomeRoleConfig, WelcomePreferences as IWelcomePreferences } from '../types/welcome.types';

interface WelcomeCardSectionProps {
  userName: string;
  roleConfig: WelcomeRoleConfig;
  isCompleting: boolean;
  preferences: IWelcomePreferences;
  setPreferences: React.Dispatch<React.SetStateAction<IWelcomePreferences>>;
  onEnterWorkspace: () => void;
}

export const WelcomeCardSection: React.FC<WelcomeCardSectionProps> = ({
  userName,
  roleConfig,
  isCompleting,
  preferences,
  setPreferences,
  onEnterWorkspace,
}) => {
  return (
    <div className="w-full max-w-3xl bg-white rounded-2xl border border-slate-200/90 shadow-[0_8px_30px_rgb(0,0,0,0.06)] p-6 sm:p-10 transition-all duration-300 mx-auto space-y-8 animate-in fade-in duration-300">
      <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-blue-50/80 border border-blue-200/60 text-xs font-semibold text-blue-700">
        <Sparkles className="w-3.5 h-3.5 text-blue-600" />
        <span>One-Time Workspace Setup</span>
      </div>

      <WelcomeRoleCard userName={userName} roleConfig={roleConfig} />

      <WelcomePreferences preferences={preferences} setPreferences={setPreferences} />

      <div className="pt-2 flex flex-col items-center gap-3">
        <button
          type="button"
          onClick={onEnterWorkspace}
          disabled={isCompleting}
          className="w-full sm:w-auto min-w-[260px] flex items-center justify-center gap-2.5 px-8 py-3.5 rounded-xl font-bold text-sm sm:text-base text-white bg-slate-900 hover:bg-slate-800 shadow-sm hover:shadow-md transition-all duration-150 cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed group active:scale-[0.99]"
        >
          {isCompleting ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              <span>Provisioning Workspace...</span>
            </>
          ) : (
            <>
              <span>Continue to Workspace</span>
              <ArrowRight className="w-4 h-4 transition-transform group-hover:translate-x-1" />
            </>
          )}
        </button>

        <p className="text-xs text-slate-400 text-center">
          Configured for your <span className="font-semibold text-slate-600">{roleConfig.roleBadge}</span> seat. You will not see this page again.
        </p>
      </div>
    </div>
  );
};
