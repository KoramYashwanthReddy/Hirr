import { CompanyNavGroup } from '../types/company-common.types';
import { COMPANY_OWNER_NAV_GROUPS } from './company-nav.data';
import {
  COMPANY_ADMIN_NAV_GROUPS,
  HIRING_MANAGER_NAV_GROUPS,
  INTERVIEWER_NAV_GROUPS,
  RECRUITER_NAV_GROUPS,
} from './company-role-navs.data';

export interface ResolvedRoleNav {
  navGroups: CompanyNavGroup[];
  roleLabel?: string;
}

const ROLE_NAV_ENTRIES: Array<{
  role: string;
  prefixes: string[];
  navGroups: CompanyNavGroup[];
  roleLabel: string;
}> = [
  { role: 'COMPANY_ADMIN', prefixes: ['/app/company-admin', '/company-admin'], navGroups: COMPANY_ADMIN_NAV_GROUPS, roleLabel: 'Company Admin' },
  { role: 'HIRING_MANAGER', prefixes: ['/app/hiring-manager', '/hiring-manager'], navGroups: HIRING_MANAGER_NAV_GROUPS, roleLabel: 'Hiring Manager' },
  { role: 'INTERVIEWER', prefixes: ['/app/interviewer', '/interviewer'], navGroups: INTERVIEWER_NAV_GROUPS, roleLabel: 'Interviewer' },
  { role: 'RECRUITER', prefixes: ['/app/recruiter', '/recruiter'], navGroups: RECRUITER_NAV_GROUPS, roleLabel: 'Recruiter' },
];

/**
 * Resolves sidebar navigation groups and role label from the active route path or role.
 */
export function resolveCompanyRoleNav(pathname: string, activeRole?: string | null): ResolvedRoleNav {
  const pathMatch = ROLE_NAV_ENTRIES.find((entry) =>
    entry.prefixes.some((prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`)),
  );
  if (pathMatch) {
    return { navGroups: pathMatch.navGroups, roleLabel: pathMatch.roleLabel };
  }

  const normalizedRole = activeRole?.trim().toUpperCase();
  const roleMatch = normalizedRole ? ROLE_NAV_ENTRIES.find((entry) => entry.role === normalizedRole) : undefined;
  if (roleMatch) {
    return { navGroups: roleMatch.navGroups, roleLabel: roleMatch.roleLabel };
  }

  return { navGroups: COMPANY_OWNER_NAV_GROUPS };
}
