package com.hyrrapp.notification.capacity.service;

import com.hyrrapp.notification.capacity.model.CapacityBenchmarkResultDto;
import com.hyrrapp.notification.capacity.model.CapacityModelDto;
import com.hyrrapp.notification.capacity.model.SaturationCheckResultDto;

public interface CapacityPlanningService {

    CapacityModelDto calculateCapacityModel();

    SaturationCheckResultDto checkCapacitySaturation();

    double estimateQueueDrainTime(long pendingItems, double processingRate, double arrivalRate);

    CapacityBenchmarkResultDto runBenchmarkSimulation(int concurrency, int iterations);
}

