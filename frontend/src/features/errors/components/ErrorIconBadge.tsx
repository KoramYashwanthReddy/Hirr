import React from 'react';
import {
  Lock,
  ShieldAlert,
  FileQuestion,
  AlertTriangle,
  AlertCircle,
  Clock,
  ServerCrash,
  AlertOctagon,
} from 'lucide-react';
import { ErrorIconType } from '../types/errors.types';
import { errorStyles } from '../styles/errors.styles';

interface ErrorIconBadgeProps {
  type: ErrorIconType;
  bgColor: string;
}

export const ErrorIconBadge: React.FC<ErrorIconBadgeProps> = ({ type, bgColor }) => {
  const renderIcon = () => {
    switch (type) {
      case 'unauthorized':
        return <Lock className="w-8 h-8 text-blue-600" aria-hidden="true" />;
      case 'forbidden':
        return <ShieldAlert className="w-8 h-8 text-amber-600" aria-hidden="true" />;
      case 'notFound':
        return <FileQuestion className="w-8 h-8 text-rose-600" aria-hidden="true" />;
      case 'badRequest':
        return <AlertCircle className="w-8 h-8 text-rose-600" aria-hidden="true" />;
      case 'rateLimit':
        return <Clock className="w-8 h-8 text-indigo-600" aria-hidden="true" />;
      case 'serverError':
        return <AlertTriangle className="w-8 h-8 text-amber-600" aria-hidden="true" />;
      case 'serviceUnavailable':
        return <ServerCrash className="w-8 h-8 text-purple-600" aria-hidden="true" />;
      case 'generic':
      default:
        return <AlertOctagon className="w-8 h-8 text-slate-700" aria-hidden="true" />;
    }
  };

  return <div className={`${errorStyles.iconWrapper} ${bgColor}`}>{renderIcon()}</div>;
};
