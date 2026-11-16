# hiringmanager backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java

Services:

- src/main/java/com/hyrrapp/modules/hiringmanager/service/JobRequisitionService.java
- src/main/java/com/hyrrapp/modules/hiringmanager/service/RequisitionApprovalWorkflowService.java

Repositories:

- src/main/java/com/hyrrapp/modules/hiringmanager/repository/CompanyRequisitionWorkflowTemplateRepository.java
- src/main/java/com/hyrrapp/modules/hiringmanager/repository/JobRequisitionAuditRepository.java
- src/main/java/com/hyrrapp/modules/hiringmanager/repository/JobRequisitionRepository.java
- src/main/java/com/hyrrapp/modules/hiringmanager/repository/RequisitionApprovalStageRepository.java

Names do not prove call relationships.
