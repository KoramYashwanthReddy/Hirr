# evaluation backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java
- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java

Services:

- src/main/java/com/hyrrapp/modules/evaluation/service/InterviewFeedbackTrackingService.java
- src/main/java/com/hyrrapp/modules/evaluation/service/ScorecardService.java

Repositories:

- src/main/java/com/hyrrapp/modules/evaluation/repository/EvaluationRevisionHistoryRepository.java
- src/main/java/com/hyrrapp/modules/evaluation/repository/ScorecardCriterionRepository.java
- src/main/java/com/hyrrapp/modules/evaluation/repository/ScorecardRepository.java

Names do not prove call relationships.
