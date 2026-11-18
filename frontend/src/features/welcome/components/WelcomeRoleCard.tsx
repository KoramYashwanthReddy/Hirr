import React from 'react';
import { Shield, Zap, Users, Briefcase, BarChart, Settings, Award } from 'lucide-react';
import { WelcomeRoleConfig, RoleHighlight } from '../types/welcome.types';

interface WelcomeRoleCardProps {
  userName: string;
  roleConfig: WelcomeRoleConfig;
}

const renderHighlightIcon = (name: RoleHighlight['iconName']) => {
  const iconProps = { className: 'w-5 h-5 text-blue-600 shrink-0' };
  switch (name) {
    case 'shield': return <Shield {...iconProps} />;
    case 'zap': return <Zap {...iconProps} />;
    case 'users': return <Users {...iconProps} />;
    case 'briefcase': return <Briefcase {...iconProps} />;
    case 'bar-chart': return <BarChart {...iconProps} />;
    case 'settings': return <Settings {...iconProps} />;
    case 'award': return <Award {...iconProps} />;
    default: return <Shield {...iconProps} />;
  }
};

export const WelcomeRoleCard: React.FC<WelcomeRoleCardProps> = ({ userName, roleConfig }) => {
  return (
    <div className="space-y-6">
      <div className="text-center space-y-2">
        <h1 className="text-2xl sm:text-3xl font-extrabold font-display tracking-tight text-slate-900">
          Welcome to Hirr, <span className="text-blue-600">{userName}</span>! 👋
        </h1>
        <p className="text-sm sm:text-base text-slate-600 max-w-lg mx-auto leading-relaxed">
          {roleConfig.description}
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-3.5 pt-2">
        {roleConfig.highlights.map((h, i) => (
          <div
            key={i}
            className="p-4 rounded-xl border border-slate-200/90 bg-white shadow-2xs hover:border-blue-200 hover:shadow-xs transition-all duration-200"
          >
            <div className="w-10 h-10 rounded-lg bg-blue-50 flex items-center justify-center mb-3">
              {renderHighlightIcon(h.iconName)}
            </div>
            <h2 className="text-sm font-bold text-slate-900 mb-1">{h.title}</h2>
            <p className="text-xs text-slate-500 leading-relaxed">{h.description}</p>
          </div>
        ))}
      </div>
    </div>
  );
};
