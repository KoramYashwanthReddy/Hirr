package com.hyrrapp.modules.calendar.ics;

import com.hyrrapp.modules.interview.entity.Interview;

public interface IcsGenerationService {

    String generateIcs(Interview interview);
}
