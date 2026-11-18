import React from 'react';
import { Sun, Moon, Laptop, Bell } from 'lucide-react';
import { WelcomePreferences as IWelcomePreferences } from '../types/welcome.types';

interface WelcomePreferencesProps {
  preferences: IWelcomePreferences;
  setPreferences: React.Dispatch<React.SetStateAction<IWelcomePreferences>>;
}

export const WelcomePreferences: React.FC<WelcomePreferencesProps> = ({
  preferences,
  setPreferences,
}) => {
  return (
    <div className="p-4 sm:p-5 rounded-xl border border-slate-200/80 bg-slate-50/50 space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <span className="text-xs font-bold text-slate-800 block">Workspace Appearance</span>
          <span className="text-[11px] text-slate-500">Select your preferred viewing theme</span>
        </div>

        <div className="flex items-center gap-1.5 bg-white p-1 rounded-lg border border-slate-200 shadow-2xs">
          {(['light', 'dark', 'system'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setPreferences((p) => ({ ...p, theme: t }))}
              className={`flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-semibold capitalize transition-all cursor-pointer ${
                preferences.theme === t
                  ? 'bg-slate-900 text-white shadow-2xs'
                  : 'text-slate-600 hover:text-slate-900 hover:bg-slate-50'
              }`}
            >
              {t === 'light' && <Sun className="w-3.5 h-3.5" />}
              {t === 'dark' && <Moon className="w-3.5 h-3.5" />}
              {t === 'system' && <Laptop className="w-3.5 h-3.5" />}
              <span>{t}</span>
            </button>
          ))}
        </div>
      </div>

      <div className="flex items-center justify-between gap-3 pt-2 border-t border-slate-200/60">
        <div className="flex items-center gap-2">
          <Bell className="w-4 h-4 text-slate-400 shrink-0" />
          <div>
            <span className="text-xs font-semibold text-slate-800 block">Activity & Security Alerts</span>
            <span className="text-[11px] text-slate-500">Receive essential email notifications for your workspace</span>
          </div>
        </div>

        <input
          id="welcome-email-alerts"
          type="checkbox"
          checked={preferences.emailAlerts}
          onChange={(e) => setPreferences((p) => ({ ...p, emailAlerts: e.target.checked }))}
          className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500/20 cursor-pointer"
        />
      </div>
    </div>
  );
};
