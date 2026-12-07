import { SupportNavKey } from '../../common/types/support-common.types';

export interface SupportModuleConfig {
  slug: string;
  title: string;
  subtitle: string;
  badgeText: string;
  accentColor: string;
  pillText: string;
  activeNav: SupportNavKey;
  requiredRoles: string[];
  summaryEndpoint?: string;
  listEndpoint: string;
}

export type SupportModuleRow = Record<string, unknown>;
