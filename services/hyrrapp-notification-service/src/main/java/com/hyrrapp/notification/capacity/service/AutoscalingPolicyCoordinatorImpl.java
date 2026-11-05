package com.hyrrapp.notification.capacity.service;

import com.hyrrapp.notification.capacity.model.AutoscalingPolicyDto;
import com.hyrrapp.notification.capacity.model.CapacityModelDto;
import com.hyrrapp.notification.capacity.model.ScaleDirection;
import com.hyrrapp.notification.capacity.model.ScalingRecommendationDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class AutoscalingPolicyCoordinatorImpl implements AutoscalingPolicyCoordinator {

    private final CapacityPlanningService capacityPlanningService;

    @Value("${hyrrapp.notification.autoscaling.min-replicas:2}")
    private int minReplicas = 2;

    @Value("${hyrrapp.notification.autoscaling.max-replicas:10}")
    private int maxReplicas = 10;

    @Value("${hyrrapp.notification.autoscaling.target-cpu:75}")
    private int targetCpu = 75;

    @Value("${hyrrapp.notification.autoscaling.target-memory:80}")
    private int targetMemory = 80;

    @Value("${hyrrapp.notification.autoscaling.target-queue-depth-per-pod:100}")
    private int targetQueueDepthPerPod = 100;

    @Value("${hyrrapp.notification.database.max-connections-total:100}")
    private int maxAllowedDbConnectionsTotal = 100;

    @Value("${hyrrapp.notification.hikari.max-pool-size:10}")
    private int dbPoolSizePerPod = 10;

    @Value("${hyrrapp.notification.database.admin-reserve-connections:10}")
    private int adminReserveConnections = 10;

    @Override
    public AutoscalingPolicyDto evaluateScalingPolicy() {
        CapacityModelDto capacityModel = capacityPlanningService.calculateCapacityModel();
        int currentReplicas = 2; // Baseline active pods

        int safeMaxReplicas = calculateSafeMaxReplicas(
                maxAllowedDbConnectionsTotal, dbPoolSizePerPod, adminReserveConnections);

        ScalingRecommendationDto recommendation = getScalingRecommendation();

        return AutoscalingPolicyDto.builder()
                .workloadName("hyrrapp-notification-service")
                .currentReplicas(currentReplicas)
                .minReplicas(minReplicas)
                .maxReplicas(maxReplicas)
                .targetCpuUtilizationPercent(targetCpu)
                .targetMemoryUtilizationPercent(targetMemory)
                .targetQueueDepthPerPod(targetQueueDepthPerPod)
                .scaleUpCooldownSeconds(15)
                .scaleDownCooldownSeconds(300)
                .maxAllowedDbConnectionsTotal(maxAllowedDbConnectionsTotal)
                .dbPoolSizePerPod(dbPoolSizePerPod)
                .maxSafeReplicasCappedByDb(safeMaxReplicas)
                .recommendedReplicas(recommendation.getDesiredReplicas())
                .recommendedAction(recommendation.getDirection())
                .scalingJustification(recommendation.getRationale())
                .evaluatedAt(Instant.now())
                .build();
    }

    @Override
    public int calculateSafeMaxReplicas(int totalAllowedDbConnections, int poolSizePerInstance, int administrativeReserve) {
        int usableConns = Math.max(0, totalAllowedDbConnections - administrativeReserve);
        if (poolSizePerInstance <= 0) {
            return 1;
        }
        return Math.max(1, usableConns / poolSizePerInstance);
    }

    @Override
    public ScalingRecommendationDto getScalingRecommendation() {
        CapacityModelDto model = capacityPlanningService.calculateCapacityModel();
        int currentReplicas = 2;
        int safeMaxReplicas = calculateSafeMaxReplicas(
                maxAllowedDbConnectionsTotal, dbPoolSizePerPod, adminReserveConnections);

        // 1. Calculate desired pods based on queue depth
        long pending = model.getPendingQueueDepth();
        int queueBasedReplicas = (int) Math.ceil((double) pending / Math.max(1, targetQueueDepthPerPod));

        // 2. Calculate desired pods based on CPU utilization
        double cpu = model.getCpuUtilizationPercent();
        int cpuBasedReplicas = (int) Math.ceil(currentReplicas * (cpu / Math.max(1, targetCpu)));

        int desired = Math.max(queueBasedReplicas, cpuBasedReplicas);
        desired = Math.max(desired, minReplicas);

        boolean constrainedByDb = false;
        String rationale = "Traffic and resource utilization within nominal thresholds";
        ScaleDirection direction = ScaleDirection.STABLE;

        if (desired > safeMaxReplicas) {
            rationale = String.format("Desired scale-out (%d pods) capped to %d pods to protect PostgreSQL connection budget (%d max conns)",
                    desired, safeMaxReplicas, maxAllowedDbConnectionsTotal);
            desired = safeMaxReplicas;
            constrainedByDb = true;
            direction = ScaleDirection.CRITICAL_SATURATION;
        } else if (desired > currentReplicas) {
            rationale = String.format("Scale-out triggered: queue depth (%d) or CPU (%.1f%%) exceeds target threshold",
                    pending, cpu);
            direction = ScaleDirection.SCALE_OUT;
        } else if (desired < currentReplicas && pending < (targetQueueDepthPerPod / 2) && cpu < (targetCpu / 2)) {
            rationale = "Scale-in triggered: queue drained and CPU low across stabilization window";
            direction = ScaleDirection.SCALE_IN;
        }

        return ScalingRecommendationDto.builder()
                .workload("hyrrapp-notification-service")
                .currentReplicas(currentReplicas)
                .desiredReplicas(desired)
                .direction(direction)
                .triggerMetric(pending > targetQueueDepthPerPod ? "queue_depth" : "cpu_utilization")
                .triggerValue(pending > targetQueueDepthPerPod ? pending : cpu)
                .rationale(rationale)
                .constrainedByDownstreamDb(constrainedByDb)
                .calculatedAt(Instant.now())
                .build();
    }
}

