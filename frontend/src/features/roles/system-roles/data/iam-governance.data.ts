import { ADMIN_NAV_ITEMS } from './admin-sidebar.data';
import type {
  AssignmentSource,
  GrantEffect,
  RelationshipType,
  ScopeType,
} from '../system-admin/types/access-governance.types';

export interface GovernanceNavTab {
  label: string;
  path: string;
}

const rolesPermissionsSubItems =
  ADMIN_NAV_ITEMS.find((item) => item.id === 'roles-permissions')?.subItems ?? [];

export const IAM_GOVERNANCE_TABS: GovernanceNavTab[] = rolesPermissionsSubItems.map((sub) => ({
  label: sub.label,
  path: sub.path,
}));

export const SCOPE_TYPES: ScopeType[] = ['COMPANY', 'PLATFORM'];
export const GRANT_EFFECTS: GrantEffect[] = ['ALLOW', 'DENY'];
export const RELATIONSHIP_TYPES: RelationshipType[] = [
  'PERMISSION_INHERITANCE',
  'ROLE_COMPOSITION',
];
export const ASSIGNMENT_SOURCES: AssignmentSource[] = [
  'ADMINISTRATIVE',
  'MEMBERSHIP',
  'INVITATION',
  'APPROVED_PROVISIONING',
  'SYSTEM_MANAGED',
  'LEGACY_COMPATIBILITY',
  'MACHINE_CONFIGURATION',
];
export const PAGE_SIZE_OPTIONS = [25, 50, 100] as const;
