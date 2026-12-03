import { featureRegistryApi } from './features-registry.api';
import { featureRolloutsApi } from './features-rollouts.api';
import { featureRulesApi } from './features-rules.api';
import { featureDiagnosticsApi } from './features-diagnostics.api';

export const systemAdminFeaturesApi = {
  ...featureRegistryApi,
  ...featureRolloutsApi,
  ...featureRulesApi,
  ...featureDiagnosticsApi,
};

export {
  featureRegistryApi,
  featureRolloutsApi,
  featureRulesApi,
  featureDiagnosticsApi,
};
