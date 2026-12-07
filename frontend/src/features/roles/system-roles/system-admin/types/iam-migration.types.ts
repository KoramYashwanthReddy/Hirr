export interface IamMigrationCount {
  code: string;
  status: string;
  records: number;
}

export interface IamMigrationInventory {
  platformRoleDefinitions: number;
  companyRoleDefinitions: number;
  permissionCatalogEntries: number;
  platformDefinitions: string[];
  companyDefinitions: string[];
  userRoles: IamMigrationCount[];
  companyMembershipRoles: IamMigrationCount[];
  canonicalRoles: IamMigrationCount[];
  customCompanyRoles: IamMigrationCount[];
  legacyMappings: IamMigrationCount[];
  canonicalAssignments: number;
  directPermissionGrants: number;
  migrationDecision: string;
  blockers: string[];
}
