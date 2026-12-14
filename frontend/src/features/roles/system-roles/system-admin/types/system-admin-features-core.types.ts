export interface FeatureFlagItem {
  id: number;
  name: string;
  flagKey: string;
  description?: string;
  desc?: string;
  category: string;
  owner?: string;
  enabled: boolean;
  status: string;
  lifecycleStatus?: string;
  version?: number;
  environment?: string;
  env?: string;
  targetingScope?: string;
  scope?: string;
  rolloutPercentage?: number;
  rollout?: number;
  tags?: string;
  moduleName?: string;
  createdBy?: string;
  updatedBy?: string;
  createdAt?: string;
  updatedAt?: string;
  formattedUpdatedAt?: string;
}

export interface FeatureFlagStats {
  totalFlags: number;
  enabledFlags: number;
  disabledFlags: number;
  archivedFlags: number;
}

export interface CreateFeatureFlagPayload {
  name: string;
  flagKey: string;
  description?: string;
  category: string;
  owner?: string;
  enabled?: boolean;
  environment?: string;
  targetingScope?: string;
  rolloutPercentage?: number;
  tags?: string;
  moduleName?: string;
}

export interface UpdateFeatureFlagPayload {
  name: string;
  description?: string;
  category: string;
  owner?: string;
  environment?: string;
  targetingScope?: string;
  rolloutPercentage?: number;
  tags?: string;
  moduleName?: string;
  version?: number;
}

export interface FeatureFlagHistoryItem {
  id: number;
  action: string;
  actorEmail?: string;
  actorId?: number;
  details?: string;
  ipAddress?: string;
  timestamp: string;
}

export interface EnvironmentItem {
  id: number;
  name: string;
  key: string;
  description?: string;
  status: 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  isDefault: boolean;
  totalFlagsCount: number;
  enabledFlagsCount: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface EnvironmentStats {
  totalEnvironments: number;
  activeEnvironments: number;
  inactiveEnvironments: number;
  runtimeEnvironment?: string;
  defaultEnvironmentKey?: string;
}

export interface CreateEnvironmentPayload {
  name: string;
  key: string;
  description?: string;
  isDefault?: boolean;
}

export interface FeatureEnvironmentConfigItem {
  featureFlagId: number;
  flagKey: string;
  featureName: string;
  category?: string;
  enabled: boolean;
  updatedAt?: string;
}

export interface DiscoveredFeatureItem {
  flagKey: string;
  sourceKey: string;
  name: string;
  description?: string;
  category?: string;
  moduleName?: string;
  targetingScope?: string;
  alreadyRegistered: boolean;
  source: string;
}

export interface FeatureCatalogDiscovery {
  implementedFeatures: DiscoveredFeatureItem[];
  categories: string[];
  modules: string[];
  owners: string[];
  targetingScopes: string[];
}
