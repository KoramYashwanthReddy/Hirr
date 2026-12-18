package com.hyrrapp.modules.jobs.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.audit.dto.*;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component @RequiredArgsConstructor
public class JobAuditTrail {
    private final EnterpriseAuditIntegrityService audit;
    private final ObjectMapper mapper;
    public AuditEventDto record(String category, String targetType, Object targetId, Long companyId,
                                String action, String actorEmail, Object snapshot) {
        var authentication=org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if(actorEmail==null && authentication!=null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getName())) actorEmail=authentication.getName();
        String actorId=authentication!=null && authentication.getPrincipal() instanceof com.hyrrapp.modules.auth.security.UserPrincipal principal ? String.valueOf(principal.getId()) : null;
        boolean systemActor = actorEmail == null;
        if(systemActor) actorEmail = "jobs-system@hyrrapp.internal";
        return audit.recordEvent(RecordAuditEventRequest.builder()
            .eventType(action).eventCategory(category).targetResourceType(targetType)
            .targetResourceId(String.valueOf(targetId)).companyId(companyId)
            .companyScope(companyId == null ? "GLOBAL" : String.valueOf(companyId))
            .chainPartitionKey(companyId == null ? "JOBS_GLOBAL" : "JOBS_COMPANY_" + companyId)
            .actorId(actorId).actorType(systemActor ? "SERVICE" : "USER").actorEmail(actorEmail)
            .action(action).outcome("SUCCESS").sourceComponent("JOBS_MONOLITH")
            .metadata(Map.of("snapshot", mapper.valueToTree(snapshot))).build(), actorEmail, "SYSTEM");
    }
}
