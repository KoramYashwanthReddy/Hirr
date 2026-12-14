package com.hyrrapp.modules.hiringmanager.store;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.hiringmanager.document.RequisitionAuditEntry;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.jobs.store.JobAuditTrail;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import java.util.*;
@Component @RequiredArgsConstructor
public class RequisitionAuditStore {
 private final JobAuditTrail trail;
 private final EnterpriseAuditIntegrityService audit;
 private final JobRequisitionRepository requisitions;
 private final ObjectMapper mapper;
 @Transactional public RequisitionAuditEntry save(RequisitionAuditEntry value) {
  if(value.getId()==null) value.setId(java.util.concurrent.ThreadLocalRandom.current().nextLong(1,1L<<53));
  if(value.getTimestamp()==null) value.setTimestamp(java.time.LocalDateTime.now());
  trail.record("JOB_REQUISITION","REQUISITION",value.getRequisitionId(),value.getCompanyId(),value.getAction(),value.getActorEmail(),value);
  return value;
 }
 public List<RequisitionAuditEntry> findByRequisitionIdOrderByTimestampDesc(Long id) {
  var req=requisitions.findById(id).orElseThrow();
  List<RequisitionAuditEntry> result=new ArrayList<>();
  for(int page=0;;page++) {
   var events=audit.resourceEvents("JOB_REQUISITION","REQUISITION",String.valueOf(id),req.getCompanyId(),PageRequest.of(page,100));
   events.forEach(e -> { try { result.add(mapper.treeToValue(mapper.readTree(e.getMetadataJson()).path("snapshot"),RequisitionAuditEntry.class)); }
    catch(com.fasterxml.jackson.core.JsonProcessingException ex) { throw new IllegalStateException("Invalid requisition audit snapshot",ex); } });
   if(!events.hasNext()) return result;
  }
 }
}
