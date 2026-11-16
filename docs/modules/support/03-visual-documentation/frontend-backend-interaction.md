# support frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L19 — @RequestMapping("/api/v1/support/admin/config")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L26 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L35 — @GetMapping("/domains")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L44 — @GetMapping("/domains/{domainCode}")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L55 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L67 — @PostMapping("/operations")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L79 — @GetMapping("/audit")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L28 — @RequestMapping("/api/v1/support/agent")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L36 — @GetMapping("/inbox")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L85 — @GetMapping("/inbox/counts")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L108 — @GetMapping("/tickets/{reference}")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L133 — @GetMapping("/tickets/{reference}/history")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L21 — @RequestMapping("/api/v1/support/ai/admin")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L28 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L34 — @GetMapping("/providers/{providerId}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L40 — @PutMapping("/providers/{providerId}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L51 — @PostMapping("/providers/{providerId}/diagnostic")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L62 — @GetMapping("/privacy-policies")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L68 — @GetMapping("/privacy-policies/{policyCode}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L74 — @PutMapping("/privacy-policies/{policyCode}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L86 — @GetMapping("/usage")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L96 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiExecutionController.java:L17 — @RequestMapping("/api/v1/support/ai")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiExecutionController.java:L23 — @PostMapping("/execute")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L22 — @RequestMapping("/api/v1")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L35 — @PostMapping("/support/ai/evaluations")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L44 — @GetMapping("/support/ai/evaluations/{evaluationId}")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L52 — @GetMapping("/support/ai/evaluations")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L66 — @GetMapping("/support/ai/evaluations/metrics")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L76 — @GetMapping("/admin/support/ai/policies")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L89 — @PostMapping("/admin/support/ai/policies")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L98 — @GetMapping("/admin/support/ai/policies/{policyId}")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L106 — @PutMapping("/admin/support/ai/policies/{policyId}")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L116 — @PostMapping("/admin/support/ai/policies/{policyId}/submit")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L125 — @PostMapping("/admin/support/ai/policies/{policyId}/approve")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L134 — @PostMapping("/admin/support/ai/policies/{policyId}/activate")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L143 — @PostMapping("/admin/support/ai/policies/{policyId}/retire")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L155 — @GetMapping("/support/ai/reviews")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L164 — @GetMapping("/support/ai/reviews/{reviewId}")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L172 — @PostMapping("/support/ai/reviews/{reviewId}/assign")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L182 — @PostMapping("/support/ai/reviews/{reviewId}/claim")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L191 — @PostMapping("/support/ai/reviews/{reviewId}/decision")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L201 — @GetMapping("/support/ai/reviews/{reviewId}/history")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L212 — @GetMapping("/admin/support/ai/fallback-policies")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L219 — @PutMapping("/admin/support/ai/fallback-policies/{policyId}")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L20 — @RequestMapping("/api/v1/support/analytics/bi")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L27 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L32 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L75 — @GetMapping("/sla-and-response")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L106 — @GetMapping("/backlog-aging")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L129 — @GetMapping("/cross-module-effectiveness")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L154 — @PostMapping("/exports")
- src/main/java/com/hyrrapp/modules/support/analytics/bi/controller/SupportBiExecutiveAnalyticsController.java:L166 — @GetMapping("/audit-ledger")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L24 — @RequestMapping("/api/v1/support/analytics")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L31 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L49 — @GetMapping("/ticket-trends")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L68 — @GetMapping("/backlog")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L81 — @GetMapping("/resolution")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L98 — @GetMapping("/distributions")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L112 — @GetMapping("/reports/tickets")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L132 — @GetMapping("/metric-definitions")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L138 — @GetMapping("/metadata")
- src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java:L152 — @GetMapping("/export/csv")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L27 — @RequestMapping("/api/v1/support/analytics/executive")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L34 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L46 — @GetMapping("/company-health")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L55 — @GetMapping("/reports")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L81 — @PostMapping("/exports")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L92 — @GetMapping("/exports")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L100 — @GetMapping("/exports/{exportId}")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L108 — @GetMapping("/exports/{exportId}/download")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L122 — @GetMapping("/exports/audit")
- src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java:L131 — @GetMapping("/metric-definitions")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L24 — @RequestMapping("/api/v1/support/analytics")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L31 — @GetMapping("/forecast/demand")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L57 — @GetMapping("/forecast/evaluation")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L68 — @GetMapping("/capacity/overview")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L78 — @PostMapping("/capacity/scenarios")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L87 — @GetMapping("/capacity/imbalance")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L96 — @GetMapping("/recurring-issues")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L105 — @GetMapping("/recurring-issues/candidates")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L114 — @PostMapping("/recurring-issues/candidates/review")
- src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java:L124 — @GetMapping("/forecast/metric-definitions")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L25 — @RequestMapping("/api/v1/support/analytics")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L32 — @GetMapping("/sla/overview")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L46 — @GetMapping("/sla/trends")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L61 — @GetMapping("/sla/breakdown")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L75 — @GetMapping("/resolution/intelligence")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L89 — @GetMapping("/escalations")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L103 — @GetMapping("/customer-experience/overview")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L117 — @GetMapping("/customer-experience/trends")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L132 — @GetMapping("/experience-resolution")
- src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java:L146 — @GetMapping("/intelligence/metric-definitions")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L22 — @RequestMapping("/api/v1/support/analytics")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L29 — @GetMapping("/agents/performance")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L44 — @GetMapping("/agents/{agentId}")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L59 — @GetMapping("/teams/performance")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L73 — @GetMapping("/teams/{teamId}")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L88 — @GetMapping("/queues/performance")
- src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java:L102 — @GetMapping("/queues/{queueId}")

Frontend candidates:

- frontend\app\admin\support\api.js
- frontend\app\admin\support\index.html
- frontend\app\admin\support\script.js
- frontend\app\admin\support\style.css
- frontend\app\admin\support-architecture\api.js
- frontend\app\admin\support-architecture\index.html
- frontend\app\admin\support-architecture\script.js
- frontend\app\admin\support-architecture\style.css
- frontend\app\admin\support-audit\api.js
- frontend\app\admin\support-audit\index.html
- frontend\app\admin\support-audit\script.js
- frontend\app\admin\support-audit\style.css
- frontend\app\admin\support-identity\api.js
- frontend\app\admin\support-identity\index.html
- frontend\app\admin\support-identity\script.js
- frontend\app\admin\support-identity\style.css
- frontend\app\admin\support-requirements\api.js
- frontend\app\admin\support-requirements\index.html
- frontend\app\admin\support-requirements\script.js
- frontend\app\admin\support-requirements\style.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as support controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
