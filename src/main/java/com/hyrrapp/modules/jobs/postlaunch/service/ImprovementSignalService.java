package com.hyrrapp.modules.jobs.postlaunch.service;

import com.hyrrapp.modules.jobs.postlaunch.dto.ImprovementSignalDto;

import java.util.List;

/**
 * Evaluates operational metrics and feedback to generate metric-driven improvement signals (Module 50).
 */
public interface ImprovementSignalService {

    List<ImprovementSignalDto> evaluateSignals();
}

