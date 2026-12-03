import { automationsRulesApi } from './automations-rules.api';
import { automationsExecutionsApi } from './automations-executions.api';
import { automationsEmergencyApi } from './automations-emergency.api';

export const systemAdminAutomationsApi = {
  ...automationsRulesApi,
  ...automationsExecutionsApi,
  ...automationsEmergencyApi,
};

export {
  automationsRulesApi,
  automationsExecutionsApi,
  automationsEmergencyApi,
};
