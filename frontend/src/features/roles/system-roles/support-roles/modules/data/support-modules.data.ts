import { SupportModuleConfig } from '../types/support-module.types';
import { INCIDENTS_MODULES } from './support-modules-incidents.data';
import { AI_MODULES } from './support-modules-ai.data';
import { ANALYTICS_MODULES } from './support-modules-analytics.data';
import { SECURITY_MODULES } from './support-modules-security.data';
import { INFRA_MODULES } from './support-modules-infra.data';

export const SUPPORT_MODULES_LIST: SupportModuleConfig[] = [
  ...INCIDENTS_MODULES,
  ...AI_MODULES,
  ...ANALYTICS_MODULES,
  ...SECURITY_MODULES,
  ...INFRA_MODULES,
];

export const SUPPORT_MODULES_BY_SLUG: Record<string, SupportModuleConfig> = Object.fromEntries(
  SUPPORT_MODULES_LIST.map((m) => [m.slug, m]),
);
