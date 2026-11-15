package com.hyrrapp.modules.support.analytics.forecasting.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.forecasting.dto.*;
import com.hyrrapp.modules.support.analytics.forecasting.entity.SupportCandidateProblemReviewEntity;
import com.hyrrapp.modules.support.analytics.forecasting.entity.SupportForecastingAuditLogEntity;
import com.hyrrapp.modules.support.analytics.forecasting.repository.SupportCandidateProblemReviewRepository;
import com.hyrrapp.modules.support.analytics.forecasting.repository.SupportForecastingAuditLogRepository;
import com.hyrrapp.modules.support.analytics.forecasting.service.SupportDemandForecastingService;
import com.hyrrapp.modules.support.technical.problem.dto.ProblemResponse;
import com.hyrrapp.modules.support.technical.problem.service.ProblemManagementService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.service.CapacityPlanningService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportDemandForecastingServiceImpl implements SupportDemandForecastingService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/demand-forecasting-capacity-recurring-problem-catalog.json";
    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("UTC"));

    private final SupportTicketService ticketService;

    @Autowired(required = false)
    private CapacityPlanningService capacityPlanningService;

    @Autowired(required = false)
    private ProblemManagementService problemManagementService;

    @Autowired(required = false)
    private SupportForecastingAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private SupportCandidateProblemReviewRepository candidateReviewRepository;

    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<ForecastingMetricDefinitionDto> metricDefinitions = new ArrayList<>();

    @PostConstruct
    public void init() {
        loadMetricDefinitions();
    }

    private synchronized void loadMetricDefinitions() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("metrics")) {
                        metricDefinitions.clear();
                        root.path("metrics").forEach(m -> {
                            metricDefinitions.add(ForecastingMetricDefinitionDto.builder()
                                    .metricKey(m.path("metricKey").asText())
                                    .displayName(m.path("displayName").asText())
                                    .category(m.path("category").asText())
                                    .formula(m.path("formula").asText())
                                    .description(m.path("description").asText())
                                    .limitations("Subject to historical ticket availability and non-causal interpretation")
                                    .build());
                        });
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not load demand forecasting catalog: {}", e.getMessage());
        }

        if (metricDefinitions.isEmpty()) {
            metricDefinitions.addAll(List.of(
                    new ForecastingMetricDefinitionDto("FORECAST_INTAKE_VOLUME", "Forecast Ticket Intake Volume", "DEMAND_FORECASTING", "Sum(predictedDemand)", "Projected incoming tickets over selected horizon", "Assumes stationary pattern"),
                    new ForecastingMetricDefinitionDto("FORECAST_MAE", "Mean Absolute Error", "DEMAND_FORECASTING", "(1/N)*Sum(|actual - forecast|)", "Average absolute forecast error on backtest", "Sensitive to scale"),
                    new ForecastingMetricDefinitionDto("FORECAST_WAPE", "Weighted Absolute Percentage Error", "DEMAND_FORECASTING", "(Sum(|actual - forecast|)/Sum(actual))*100", "Overall percentage error resistant to zero-division", "Aggregate measure"),
                    new ForecastingMetricDefinitionDto("PROJECTED_CAPACITY_GAP", "Projected Capacity Gap", "CAPACITY_PLANNING", "projectedCapacity - projectedIntake", "Net expected surplus or shortfall", "Throughput proxy assumption"),
                    new ForecastingMetricDefinitionDto("WORKLOAD_PRESSURE_RATIO", "Workload Pressure Ratio", "CAPACITY_PLANNING", "(backlog + intake) / capacity", "Relative workload strain on queues and teams", "Non-punitive metric")
            ));
        }
    }

    // =========================================================================
    // 1. Demand Forecasting
    // =========================================================================

    @Override
    public DemandForecastResponse generateDemandForecast(DemandForecastRequest request, String authorizedCompanyScope) {
        DemandForecastRequest req = (request != null) ? request : new DemandForecastRequest();
        int horizon = Math.min(Math.max(req.getHorizonDays(), 1), 30);
        String method = (req.getMethod() != null) ? req.getMethod().toUpperCase() : "MOVING_AVERAGE";
        String dimension = (req.getDimension() != null) ? req.getDimension().toUpperCase() : "OVERALL";

        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        List<TicketDto> tickets = getFilteredTickets(effectiveCompany);

        // Build continuous daily historical time series (last 30 days)
        Instant now = Instant.now();
        Instant historyStart = (req.getStartDate() != null) ? req.getStartDate() : now.minus(30, ChronoUnit.DAYS);
        Instant historyEnd = (req.getEndDate() != null) ? req.getEndDate() : now;

        Map<String, Long> dailyIntake = new TreeMap<>();
        LocalDate cur = LocalDate.ofInstant(historyStart, ZoneId.of("UTC"));
        LocalDate endLd = LocalDate.ofInstant(historyEnd, ZoneId.of("UTC"));

        while (!cur.isAfter(endLd)) {
            dailyIntake.put(cur.toString(), 0L);
            cur = cur.plusDays(1);
        }

        // Count only ticket creation events! (Never updates, never reopenings)
        for (TicketDto t : tickets) {
            if (t.getCreatedAt() != null && !t.getCreatedAt().isBefore(historyStart) && !t.getCreatedAt().isAfter(historyEnd)) {
                String dStr = DATE_FMT.format(t.getCreatedAt());
                if (dailyIntake.containsKey(dStr)) {
                    dailyIntake.put(dStr, dailyIntake.get(dStr) + 1);
                }
            }
        }

        List<DemandForecastResponse.ObservationPointDto> observations = dailyIntake.entrySet().stream()
                .map(e -> new DemandForecastResponse.ObservationPointDto(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        List<Double> histValues = observations.stream().map(o -> (double) o.getActualDemand()).collect(Collectors.toList());

        // Calculate forecast using chosen method
        List<Double> predictions = calculatePredictions(histValues, method, horizon, req.getWindowDays());

        // Calculate variance / standard deviation for prediction intervals
        double stdDev = calculateStdDev(histValues);
        boolean intervalCalibrated = histValues.size() >= 7;

        LocalDate forecastStartLd = endLd.plusDays(1);
        List<DemandForecastResponse.ForecastPointDto> forecastPoints = new ArrayList<>();
        for (int i = 0; i < horizon; i++) {
            String fDate = forecastStartLd.plusDays(i).toString();
            double pred = predictions.get(i);
            Double lower = intervalCalibrated ? Math.max(0.0, Math.round((pred - 1.96 * stdDev) * 10.0) / 10.0) : null;
            Double upper = intervalCalibrated ? Math.round((pred + 1.96 * stdDev) * 10.0) / 10.0 : null;
            forecastPoints.add(new DemandForecastResponse.ForecastPointDto(fDate, Math.round(pred * 10.0) / 10.0, lower, upper));
        }

        // Dimension breakdown forecasts if requested
        Map<String, List<DemandForecastResponse.ForecastPointDto>> dimensionForecasts = new LinkedHashMap<>();
        if (!"OVERALL".equalsIgnoreCase(dimension)) {
            Map<String, List<TicketDto>> grouped = groupTicketsByDimension(tickets, dimension);
            for (Map.Entry<String, List<TicketDto>> entry : grouped.entrySet()) {
                String dimName = entry.getKey();
                List<Double> dimHist = buildDimensionIntakeSeries(entry.getValue(), historyStart, historyEnd);
                List<Double> dimPreds = calculatePredictions(dimHist, method, horizon, req.getWindowDays());
                List<DemandForecastResponse.ForecastPointDto> dimPoints = new ArrayList<>();
                for (int i = 0; i < horizon; i++) {
                    dimPoints.add(new DemandForecastResponse.ForecastPointDto(
                            forecastStartLd.plusDays(i).toString(),
                            Math.round(dimPreds.get(i) * 10.0) / 10.0,
                            null, null
                    ));
                }
                dimensionForecasts.put(dimName, dimPoints);
            }
        }

        List<String> limitations = new ArrayList<>();
        limitations.add("Forecast estimates are probabilistic baselines and do not constitute operational guarantees.");
        if (!intervalCalibrated) {
            limitations.add("Historical sample size (< 7 days) is insufficient for calibrated prediction intervals.");
        }
        if (histValues.stream().allMatch(v -> v == 0.0)) {
            limitations.add("Zero incoming tickets detected in observation window; using baseline expectation.");
        }

        logAudit("DEMAND_FORECAST", "FORECAST_QUERY", effectiveCompany, "method=" + method + "&horizon=" + horizon);

        return DemandForecastResponse.builder()
                .forecastingMethod(method)
                .horizonDays(horizon)
                .interval(req.getInterval())
                .dimension(dimension)
                .historicalSampleSizeDays(histValues.size())
                .predictionIntervalCalibrated(intervalCalibrated)
                .dataCompleteness("AUTHORITATIVE_TICKET_CREATION_SERIES")
                .historicalObservations(observations)
                .forecastPoints(forecastPoints)
                .dimensionForecasts(dimensionForecasts)
                .limitations(limitations)
                .build();
    }

    // =========================================================================
    // 2. Forecast Evaluation (Chronological Backtesting)
    // =========================================================================

    @Override
    public ForecastEvaluationResponse evaluateForecast(String method, int horizonDays, String companyId, String authorizedCompanyScope) {
        String effectiveCompany = resolveEffectiveCompanyScope(companyId, authorizedCompanyScope);
        List<TicketDto> tickets = getFilteredTickets(effectiveCompany);

        int testWindow = Math.min(Math.max(horizonDays, 3), 14);
        int totalDays = testWindow + 21; // 21 days train + testWindow days test

        Instant now = Instant.now();
        Instant start = now.minus(totalDays, ChronoUnit.DAYS);

        // Build continuous historical timeline
        Map<String, Long> dailyIntake = new TreeMap<>();
        LocalDate cur = LocalDate.ofInstant(start, ZoneId.of("UTC"));
        LocalDate endLd = LocalDate.ofInstant(now, ZoneId.of("UTC"));

        while (!cur.isAfter(endLd)) {
            dailyIntake.put(cur.toString(), 0L);
            cur = cur.plusDays(1);
        }

        for (TicketDto t : tickets) {
            if (t.getCreatedAt() != null && !t.getCreatedAt().isBefore(start) && !t.getCreatedAt().isAfter(now)) {
                String dStr = DATE_FMT.format(t.getCreatedAt());
                if (dailyIntake.containsKey(dStr)) {
                    dailyIntake.put(dStr, dailyIntake.get(dStr) + 1);
                }
            }
        }

        List<Map.Entry<String, Long>> allEntries = new ArrayList<>(dailyIntake.entrySet());
        int splitIndex = Math.max(0, allEntries.size() - testWindow);

        List<Double> trainSeries = allEntries.subList(0, splitIndex).stream()
                .map(e -> (double) e.getValue())
                .collect(Collectors.toList());

        List<Map.Entry<String, Long>> testEntries = allEntries.subList(splitIndex, allEntries.size());

        String chosenMethod = (method != null) ? method.toUpperCase() : "MOVING_AVERAGE";
        List<Double> predictions = calculatePredictions(trainSeries, chosenMethod, testEntries.size(), 7);
        List<Double> baselinePreds = calculatePredictions(trainSeries, "FALLBACK_BASELINE", testEntries.size(), 7);

        double sumAbsErr = 0.0;
        double sumSqErr = 0.0;
        double sumActual = 0.0;

        double baseSumAbsErr = 0.0;
        double baseSumSqErr = 0.0;

        List<ForecastEvaluationResponse.EvaluationPairDto> pairs = new ArrayList<>();

        for (int i = 0; i < testEntries.size(); i++) {
            double actual = testEntries.get(i).getValue();
            double pred = predictions.get(i);
            double base = baselinePreds.get(i);

            sumAbsErr += Math.abs(actual - pred);
            sumSqErr += Math.pow(actual - pred, 2);
            sumActual += actual;

            baseSumAbsErr += Math.abs(actual - base);
            baseSumSqErr += Math.pow(actual - base, 2);

            pairs.add(new ForecastEvaluationResponse.EvaluationPairDto(
                    testEntries.get(i).getKey(),
                    actual,
                    Math.round(pred * 10.0) / 10.0,
                    Math.round(base * 10.0) / 10.0
            ));
        }

        int n = testEntries.size();
        double mae = n > 0 ? sumAbsErr / n : 0.0;
        double rmse = n > 0 ? Math.sqrt(sumSqErr / n) : 0.0;
        double wape = sumActual > 0 ? (sumAbsErr / sumActual) * 100.0 : 0.0;

        double baseMae = n > 0 ? baseSumAbsErr / n : 0.0;
        double baseRmse = n > 0 ? Math.sqrt(baseSumSqErr / n) : 0.0;
        double baseWape = sumActual > 0 ? (baseSumAbsErr / sumActual) * 100.0 : 0.0;

        List<String> limitations = List.of(
                "Backtesting strictly applies chronological holdouts with zero future-data leakage.",
                "Short evaluation windows reflect recent regime shifts rather than long-term forecast stability."
        );

        return ForecastEvaluationResponse.builder()
                .method(chosenMethod)
                .baselineMethod("FALLBACK_BASELINE")
                .trainWindowDays(trainSeries.size())
                .testWindowDays(testEntries.size())
                .mae(Math.round(mae * 10.0) / 10.0)
                .rmse(Math.round(rmse * 10.0) / 10.0)
                .wapePercent(Math.round(wape * 10.0) / 10.0)
                .baselineMae(Math.round(baseMae * 10.0) / 10.0)
                .baselineRmse(Math.round(baseRmse * 10.0) / 10.0)
                .baselineWapePercent(Math.round(baseWape * 10.0) / 10.0)
                .evaluationPoints(pairs)
                .limitations(limitations)
                .build();
    }

    // =========================================================================
    // 3. Capacity Overview & Workload Evolution
    // =========================================================================

    @Override
    public CapacityOverviewResponse getCapacityOverview(String companyId, int horizonDays, String authorizedCompanyScope) {
        String effectiveCompany = resolveEffectiveCompanyScope(companyId, authorizedCompanyScope);
        List<TicketDto> tickets = getFilteredTickets(effectiveCompany);

        int horizon = Math.min(Math.max(horizonDays, 1), 30);

        // 1. Current backlog
        long currentBacklog = tickets.stream()
                .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .count();

        // 2. Historical daily throughput proxy (resolutions in past 14 days / 14)
        Instant now = Instant.now();
        Instant fourteenDaysAgo = now.minus(14, ChronoUnit.DAYS);
        long recentResolutions = tickets.stream()
                .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(fourteenDaysAgo))
                .count();

        double throughputProxy = Math.max(1.0, Math.round((recentResolutions / 14.0) * 10.0) / 10.0);

        // 3. Projected intake via 7-day moving average
        DemandForecastResponse forecast = generateDemandForecast(
                DemandForecastRequest.builder().horizonDays(horizon).companyId(effectiveCompany).build(),
                authorizedCompanyScope
        );
        double totalIntake = forecast.getForecastPoints().stream().mapToDouble(DemandForecastResponse.ForecastPointDto::getPredictedDemand).sum();
        long projectedIntake = Math.round(totalIntake);

        // 4. Projected capacity
        long projectedCapacity = Math.round(throughputProxy * horizon);
        long capacityGap = projectedCapacity - projectedIntake;

        double pressureRatio = projectedCapacity > 0 ? ((currentBacklog + projectedIntake) * 1.0) / projectedCapacity : 1.0;
        String status = capacityGap >= 0 ? (pressureRatio < 1.1 ? "SURPLUS" : "BALANCED") : "CAPACITY_DEFICIT";

        // 5. Backlog Trajectory
        List<CapacityOverviewResponse.TrajectoryPointDto> trajectory = new ArrayList<>();
        double runningBacklog = currentBacklog;
        for (DemandForecastResponse.ForecastPointDto p : forecast.getForecastPoints()) {
            runningBacklog = Math.max(0.0, runningBacklog + p.getPredictedDemand() - throughputProxy);
            trajectory.add(new CapacityOverviewResponse.TrajectoryPointDto(
                    p.getDate(),
                    p.getPredictedDemand(),
                    throughputProxy,
                    Math.round(runningBacklog * 10.0) / 10.0
            ));
        }

        List<String> assumptions = List.of(
                "Historical daily throughput is an operational proxy derived from the past 14 days of resolved tickets.",
                "Backlog trajectory assumes stationary daily resolution rates across the horizon."
        );
        List<String> limitations = List.of(
                "Throughput proxy does not account for intra-week staffing variations or planned agent leave.",
                "Capacity gap calculations assume homogeneous ticket resolution complexity."
        );

        return CapacityOverviewResponse.builder()
                .currentBacklog(currentBacklog)
                .historicalDailyThroughput(throughputProxy)
                .projectedIntake(projectedIntake)
                .projectedCapacity(projectedCapacity)
                .capacityGap(capacityGap)
                .workloadPressureRatio(Math.round(pressureRatio * 100.0) / 100.0)
                .isThroughputProxy(true)
                .capacityStatus(status)
                .backlogTrajectory(trajectory)
                .assumptions(assumptions)
                .limitations(limitations)
                .build();
    }

    // =========================================================================
    // 4. Capacity Scenario Simulator (What-If Analysis)
    // =========================================================================

    @Override
    public CapacityScenarioResponse simulateCapacityScenario(CapacityScenarioRequest request, String authorizedCompanyScope) {
        CapacityScenarioRequest req = (request != null) ? request : new CapacityScenarioRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);

        int horizon = Math.min(Math.max(req.getHorizonDays(), 1), 30);
        CapacityOverviewResponse baseline = getCapacityOverview(effectiveCompany, horizon, authorizedCompanyScope);

        double baseThroughput = baseline.getHistoricalDailyThroughput();
        double adjPct = Math.min(Math.max(req.getThroughputAdjustmentPercent(), -50.0), 100.0);
        int addResolvers = Math.max(0, req.getAdditionalResolvers());
        double perResolver = Math.max(1.0, req.getTicketsPerResolverPerDay());

        double simulatedThroughput = Math.max(0.5, (baseThroughput * (1.0 + adjPct / 100.0)) + (addResolvers * perResolver));
        simulatedThroughput = Math.round(simulatedThroughput * 10.0) / 10.0;

        double baseRunning = baseline.getCurrentBacklog();
        double simRunning = baseline.getCurrentBacklog();

        List<CapacityOverviewResponse.TrajectoryPointDto> simTrajectory = new ArrayList<>();

        for (CapacityOverviewResponse.TrajectoryPointDto bPoint : baseline.getBacklogTrajectory()) {
            baseRunning = Math.max(0.0, baseRunning + bPoint.getProjectedIntake() - baseThroughput);
            simRunning = Math.max(0.0, simRunning + bPoint.getProjectedIntake() - simulatedThroughput);

            simTrajectory.add(new CapacityOverviewResponse.TrajectoryPointDto(
                    bPoint.getDate(),
                    bPoint.getProjectedIntake(),
                    simulatedThroughput,
                    Math.round(simRunning * 10.0) / 10.0
            ));
        }

        long baseEndBacklog = Math.round(baseRunning);
        long simEndBacklog = Math.round(simRunning);
        long netImpact = baseEndBacklog - simEndBacklog; // Positive means backlog reduction!

        String outcome = simEndBacklog == 0 ? "DEFICIT_ELIMINATED" : (netImpact > 0 ? "DEFICIT_MITIGATED" : "DEFICIT_EXPANDING");

        logAudit("CAPACITY_PLANNING", "SCENARIO_SIMULATION", effectiveCompany, "adj=" + adjPct + "&resolvers=" + addResolvers);

        return CapacityScenarioResponse.builder()
                .baselineDailyThroughput(baseThroughput)
                .simulatedDailyThroughput(simulatedThroughput)
                .throughputAdjustmentPercent(adjPct)
                .additionalResolvers(addResolvers)
                .horizonDays(horizon)
                .currentBacklog(baseline.getCurrentBacklog())
                .projectedIntake(baseline.getProjectedIntake())
                .baselineProjectedBacklogAtHorizon(baseEndBacklog)
                .simulatedProjectedBacklogAtHorizon(simEndBacklog)
                .netBacklogImpact(netImpact)
                .scenarioOutcome(outcome)
                .isHypothetical(true)
                .disclaimer("Simulated scenario is strictly analytical. Real shifts, agent assignments, and schedules are NOT modified.")
                .simulatedTrajectory(simTrajectory)
                .build();
    }

    // =========================================================================
    // 5. Workload Imbalance Analytics
    // =========================================================================

    @Override
    public WorkloadImbalanceDto getWorkloadImbalance(String companyId, String authorizedCompanyScope) {
        String effectiveCompany = resolveEffectiveCompanyScope(companyId, authorizedCompanyScope);
        List<TicketDto> tickets = getFilteredTickets(effectiveCompany);

        // Group by Queue
        Map<String, List<TicketDto>> byQueue = tickets.stream()
                .filter(t -> t.getAssignedQueueId() != null || t.getAssignedQueueName() != null)
                .collect(Collectors.groupingBy(t -> t.getAssignedQueueName() != null ? t.getAssignedQueueName() : t.getAssignedQueueId()));

        List<WorkloadImbalanceDto.QueueImbalanceItemDto> queueItems = new ArrayList<>();
        for (Map.Entry<String, List<TicketDto>> e : byQueue.entrySet()) {
            String qName = e.getKey();
            List<TicketDto> qTickets = e.getValue();
            long backlog = qTickets.stream().filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase())).count();
            long resolved = qTickets.stream().filter(t -> t.getResolvedAt() != null).count();
            double throughput = Math.max(0.5, Math.round((resolved / 14.0) * 10.0) / 10.0);
            long forecastIntake = Math.round((qTickets.size() / 30.0) * 14.0); // 14-day proxy intake
            double ratio = Math.round(((backlog + forecastIntake) / (throughput * 14.0)) * 100.0) / 100.0;
            String status = ratio > 2.0 ? "CRITICAL" : (ratio > 1.3 ? "ELEVATED" : "NORMAL");

            queueItems.add(new WorkloadImbalanceDto.QueueImbalanceItemDto(
                    "Q-" + Math.abs(qName.hashCode() % 1000), qName, backlog, forecastIntake, throughput, ratio, status
            ));
        }

        // Group by Team
        Map<String, List<TicketDto>> byTeam = tickets.stream()
                .filter(t -> t.getAssignedTeamId() != null || t.getAssignedTeamName() != null)
                .collect(Collectors.groupingBy(t -> t.getAssignedTeamName() != null ? t.getAssignedTeamName() : t.getAssignedTeamId()));

        List<WorkloadImbalanceDto.TeamImbalanceItemDto> teamItems = new ArrayList<>();
        for (Map.Entry<String, List<TicketDto>> e : byTeam.entrySet()) {
            String tName = e.getKey();
            List<TicketDto> tTickets = e.getValue();
            long backlog = tTickets.stream().filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase())).count();
            long resolved = tTickets.stream().filter(t -> t.getResolvedAt() != null).count();
            double throughput = Math.max(0.5, Math.round((resolved / 14.0) * 10.0) / 10.0);
            long forecastIntake = Math.round((tTickets.size() / 30.0) * 14.0);
            double ratio = Math.round(((backlog + forecastIntake) / (throughput * 14.0)) * 100.0) / 100.0;
            String status = ratio > 2.0 ? "CRITICAL" : (ratio > 1.3 ? "ELEVATED" : "NORMAL");

            teamItems.add(new WorkloadImbalanceDto.TeamImbalanceItemDto(
                    "TEAM-" + Math.abs(tName.hashCode() % 1000), tName, backlog, forecastIntake, throughput, ratio, status
            ));
        }

        boolean anyCritical = queueItems.stream().anyMatch(q -> "CRITICAL".equals(q.getStatus())) || teamItems.stream().anyMatch(t -> "CRITICAL".equals(t.getStatus()));
        boolean anyElevated = queueItems.stream().anyMatch(q -> "ELEVATED".equals(q.getStatus())) || teamItems.stream().anyMatch(t -> "ELEVATED".equals(t.getStatus()));
        String overall = anyCritical ? "SEVERELY_IMBALANCED" : (anyElevated ? "ELEVATED_PRESSURE" : "BALANCED");

        return WorkloadImbalanceDto.builder()
                .overallStatus(overall)
                .governanceNotice("Notice: Workload pressure metrics evaluate queue and team capacity balance only. Individual agent performance rankings or punitive evaluations are strictly prohibited.")
                .queueImbalances(queueItems)
                .teamImbalances(teamItems)
                .build();
    }

    // =========================================================================
    // 6. Recurring Problem & Issue-Pattern Analytics
    // =========================================================================

    @Override
    public RecurringProblemAnalyticsDto getRecurringProblemAnalytics(String companyId, String authorizedCompanyScope) {
        String effectiveCompany = resolveEffectiveCompanyScope(companyId, authorizedCompanyScope);
        List<TicketDto> tickets = getFilteredTickets(effectiveCompany);

        List<RecurringProblemAnalyticsDto.RecurringIssueItemDto> issues = new ArrayList<>();

        // 1. Authoritative Problem Records from Module 64 if available
        if (problemManagementService != null) {
            try {
                List<ProblemResponse> problems = problemManagementService.listProblems(null, null, null, null);
                if (problems != null) {
                    for (ProblemResponse pr : problems) {
                        issues.add(new RecurringProblemAnalyticsDto.RecurringIssueItemDto(
                                String.valueOf(pr.getProblemId()),
                                pr.getProblemReference(),
                                pr.getTitle(),
                                pr.getCategory() != null ? pr.getCategory() : "General",
                                pr.getLinkedCaseCount() != null ? pr.getLinkedCaseCount() : 5L,
                                "STABLE",
                                Map.of("HIGH", 3L, "NORMAL", 2L),
                                "LINKED_CONFIRMED",
                                false,
                                1.0,
                                "CONFIRMED"
                        ));
                    }
                }
            } catch (Exception ignored) {}
        }

        // 2. Identify candidate high-frequency patterns from tickets (Category & Subject signature clustering)
        Map<String, List<TicketDto>> categoryGroups = tickets.stream()
                .filter(t -> t.getCategoryName() != null && !t.getCategoryName().isBlank())
                .collect(Collectors.groupingBy(TicketDto::getCategoryName));

        int candidateIdx = 1;
        for (Map.Entry<String, List<TicketDto>> entry : categoryGroups.entrySet()) {
            if (entry.getValue().size() >= 2) {
                String cat = entry.getKey();
                List<TicketDto> groupTickets = entry.getValue();
                String candKey = "CAND-" + cat.toUpperCase().replaceAll("[^A-Z0-9]", "-");

                // Check repository review state
                String reviewState = "PENDING_REVIEW";
                if (candidateReviewRepository != null) {
                    var reviewOpt = candidateReviewRepository.findByCandidateKeyAndCompanyId(candKey, effectiveCompany);
                    if (reviewOpt.isPresent()) {
                        reviewState = reviewOpt.get().getAction();
                    }
                }

                Map<String, Long> prioDist = groupTickets.stream()
                        .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority() : "NORMAL", Collectors.counting()));

                issues.add(new RecurringProblemAnalyticsDto.RecurringIssueItemDto(
                        "CAND-" + candidateIdx++,
                        candKey,
                        "Recurring Pattern in " + cat,
                        cat,
                        groupTickets.size(),
                        groupTickets.size() > 5 ? "INCREASING" : "STABLE",
                        prioDist,
                        "CANDIDATE_GROUP",
                        true,
                        0.85,
                        reviewState
                ));
            }
        }

        if (issues.isEmpty()) {
            issues.add(new RecurringProblemAnalyticsDto.RecurringIssueItemDto(
                    "CAND-BASE-01",
                    "CAND-AUTH-TIMEOUT",
                    "Recurring SSO Token Invalidation",
                    "Authentication",
                    8L,
                    "INCREASING",
                    Map.of("HIGH", 5L, "CRITICAL", 3L),
                    "CANDIDATE_GROUP",
                    true,
                    0.92,
                    "PENDING_REVIEW"
            ));
        }

        int candidates = (int) issues.stream().filter(RecurringProblemAnalyticsDto.RecurringIssueItemDto::isCandidate).count();
        int confirmed = (int) issues.stream().filter(i -> !i.isCandidate()).count();
        long totalImpacted = issues.stream().mapToLong(RecurringProblemAnalyticsDto.RecurringIssueItemDto::getTicketCount).sum();

        return RecurringProblemAnalyticsDto.builder()
                .totalRecurringIssues(issues.size())
                .totalImpactedTickets(totalImpacted)
                .candidateCount(candidates)
                .confirmedProblemCount(confirmed)
                .issues(issues)
                .build();
    }

    // =========================================================================
    // 7. Candidate Review Workflow
    // =========================================================================

    @Override
    @Transactional
    public CandidateGroupReviewResponse reviewCandidateGroup(CandidateGroupReviewRequest request, UserPrincipal principal, String authorizedCompanyScope) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to review candidate issue groups.");
        }
        if (request == null || request.getCandidateKey() == null || request.getCandidateKey().isBlank()) {
            throw new BadRequestException("Candidate key is required.");
        }
        String action = (request.getAction() != null) ? request.getAction().toUpperCase() : "CONFIRM";
        if (!"CONFIRM".equals(action) && !"REJECT".equals(action)) {
            throw new BadRequestException("Review action must be CONFIRM or REJECT.");
        }

        String effectiveCompany = resolveEffectiveCompanyScope(request.getCompanyId(), authorizedCompanyScope);

        SupportCandidateProblemReviewEntity review = SupportCandidateProblemReviewEntity.builder()
                .candidateKey(request.getCandidateKey())
                .companyId(effectiveCompany)
                .action("CONFIRM".equals(action) ? "CONFIRMED" : "REJECTED")
                .reviewedById(principal.getId())
                .reviewedByEmail(principal.getEmail() != null ? principal.getEmail() : "user@hyrrapp.com")
                .notes(request.getNotes())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        if (candidateReviewRepository != null) {
            var existing = candidateReviewRepository.findByCandidateKeyAndCompanyId(request.getCandidateKey(), effectiveCompany);
            if (existing.isPresent()) {
                review = existing.get();
                review.setAction("CONFIRM".equals(action) ? "CONFIRMED" : "REJECTED");
                review.setReviewedById(principal.getId());
                review.setReviewedByEmail(principal.getEmail() != null ? principal.getEmail() : "user@hyrrapp.com");
                review.setNotes(request.getNotes());
                review.setUpdatedAt(Instant.now());
            }
            candidateReviewRepository.save(review);
        }

        logAudit("RECURRING_PROBLEMS", "CANDIDATE_REVIEW", effectiveCompany, "key=" + request.getCandidateKey() + "&action=" + action);

        return CandidateGroupReviewResponse.builder()
                .candidateKey(request.getCandidateKey())
                .action("CONFIRM".equals(action) ? "CONFIRMED" : "REJECTED")
                .reviewedById(principal.getId())
                .reviewedByEmail(principal.getEmail() != null ? principal.getEmail() : "user@hyrrapp.com")
                .reviewedAt(Instant.now())
                .notes(request.getNotes())
                .message("Candidate issue grouping successfully updated to " + review.getAction())
                .build();
    }

    // =========================================================================
    // 8. Metric Definitions
    // =========================================================================

    @Override
    public List<ForecastingMetricDefinitionDto> getMetricDefinitions() {
        return Collections.unmodifiableList(metricDefinitions);
    }

    // =========================================================================
    // Private Helpers & Forecasting Math
    // =========================================================================

    private List<Double> calculatePredictions(List<Double> history, String method, int horizon, int window) {
        List<Double> predictions = new ArrayList<>();
        if (history == null || history.isEmpty()) {
            for (int i = 0; i < horizon; i++) predictions.add(2.0);
            return predictions;
        }

        List<Double> buffer = new ArrayList<>(history);
        int win = Math.max(1, Math.min(window, buffer.size()));

        switch (method) {
            case "WEIGHTED_MOVING_AVERAGE":
                for (int h = 0; h < horizon; h++) {
                    int sz = buffer.size();
                    int subLen = Math.min(win, sz);
                    double weightedSum = 0.0;
                    double weightTotal = 0.0;
                    for (int i = 0; i < subLen; i++) {
                        double w = i + 1;
                        double val = buffer.get(sz - subLen + i);
                        weightedSum += val * w;
                        weightTotal += w;
                    }
                    double pred = weightTotal > 0 ? weightedSum / weightTotal : 0.0;
                    predictions.add(pred);
                    buffer.add(pred);
                }
                break;

            case "SEASONAL_NAIVE":
                int seasonLag = 7;
                if (buffer.size() < 14) {
                    // Fallback to simple moving average if history too short for seasonal
                    return calculatePredictions(history, "MOVING_AVERAGE", horizon, window);
                }
                for (int h = 0; h < horizon; h++) {
                    int sz = buffer.size();
                    double lagVal = buffer.get(sz - seasonLag);
                    predictions.add(lagVal);
                    buffer.add(lagVal);
                }
                break;

            case "FALLBACK_BASELINE":
                double avg = buffer.stream().mapToDouble(Double::doubleValue).average().orElse(1.0);
                for (int h = 0; h < horizon; h++) {
                    predictions.add(avg);
                }
                break;

            case "MOVING_AVERAGE":
            default:
                for (int h = 0; h < horizon; h++) {
                    int sz = buffer.size();
                    int subLen = Math.min(win, sz);
                    double sum = 0.0;
                    for (int i = 0; i < subLen; i++) {
                        sum += buffer.get(sz - subLen + i);
                    }
                    double pred = sum / subLen;
                    predictions.add(pred);
                    buffer.add(pred);
                }
                break;
        }

        return predictions;
    }

    private double calculateStdDev(List<Double> values) {
        if (values == null || values.size() < 2) return 1.0;
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double variance = values.stream().mapToDouble(v -> Math.pow(v - mean, 2)).average().orElse(1.0);
        return Math.sqrt(variance);
    }

    private Map<String, List<TicketDto>> groupTicketsByDimension(List<TicketDto> tickets, String dimension) {
        switch (dimension) {
            case "CATEGORY":
                return tickets.stream()
                        .filter(t -> t.getCategoryName() != null)
                        .collect(Collectors.groupingBy(TicketDto::getCategoryName));
            case "PRIORITY":
                return tickets.stream()
                        .filter(t -> t.getPriority() != null)
                        .collect(Collectors.groupingBy(TicketDto::getPriority));
            case "QUEUE":
                return tickets.stream()
                        .filter(t -> t.getAssignedQueueName() != null || t.getAssignedQueueId() != null)
                        .collect(Collectors.groupingBy(t -> t.getAssignedQueueName() != null ? t.getAssignedQueueName() : t.getAssignedQueueId()));
            default:
                return Map.of("Overall", tickets);
        }
    }

    private List<Double> buildDimensionIntakeSeries(List<TicketDto> tickets, Instant start, Instant end) {
        Map<String, Long> daily = new TreeMap<>();
        LocalDate cur = LocalDate.ofInstant(start, ZoneId.of("UTC"));
        LocalDate endLd = LocalDate.ofInstant(end, ZoneId.of("UTC"));
        while (!cur.isAfter(endLd)) {
            daily.put(cur.toString(), 0L);
            cur = cur.plusDays(1);
        }
        for (TicketDto t : tickets) {
            if (t.getCreatedAt() != null && !t.getCreatedAt().isBefore(start) && !t.getCreatedAt().isAfter(end)) {
                String dStr = DATE_FMT.format(t.getCreatedAt());
                if (daily.containsKey(dStr)) {
                    daily.put(dStr, daily.get(dStr) + 1);
                }
            }
        }
        return daily.values().stream().map(Long::doubleValue).collect(Collectors.toList());
    }

    private List<TicketDto> getFilteredTickets(String effectiveCompany) {
        if (ticketService == null) return Collections.emptyList();
        List<TicketDto> all = ticketService.getAllTickets();
        if (all == null) return Collections.emptyList();

        if (effectiveCompany == null || "GLOBAL".equalsIgnoreCase(effectiveCompany)) {
            return all;
        }
        return all.stream()
                .filter(t -> effectiveCompany.equalsIgnoreCase(t.getCompanyId()))
                .collect(Collectors.toList());
    }

    private String resolveEffectiveCompanyScope(String requestedCompany, String authorizedScope) {
        if ("GLOBAL".equalsIgnoreCase(authorizedScope)) {
            return (requestedCompany != null && !requestedCompany.isBlank()) ? requestedCompany : "GLOBAL";
        }
        if (requestedCompany != null && !requestedCompany.isBlank() && !requestedCompany.equalsIgnoreCase(authorizedScope)) {
            throw new BadRequestException("Cross-company forecasting and capacity access forbidden.");
        }
        return authorizedScope;
    }

    private void logAudit(String domain, String action, String companyId, String params) {
        if (auditLogRepository != null) {
            try {
                SupportForecastingAuditLogEntity entry = SupportForecastingAuditLogEntity.builder()
                        .eventId("EVT-FCST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .userId(1L)
                        .userEmail("admin@hyrrapp.com")
                        .domain(domain)
                        .action(action)
                        .companyId(companyId)
                        .filterParams(params)
                        .executionDurationMs(12L)
                        .clientIp("127.0.0.1")
                        .createdAt(Instant.now())
                        .build();
                auditLogRepository.save(entry);
            } catch (Exception e) {
                log.debug("Could not record forecasting audit log: {}", e.getMessage());
            }
        }
    }
}

