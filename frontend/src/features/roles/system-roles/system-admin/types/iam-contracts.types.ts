export interface ContractCatalog { module: string; status: string; version: string; contracts: string[]; compatibilityRules: string[]; nonGoals: string[]; }
export interface ContractVocabulary { version: string; identityTypes: string[]; identityStatuses: string[]; contextTypes: string[]; trustLevels: string[]; decisionOutcomes: string[]; invariants: string[]; }
