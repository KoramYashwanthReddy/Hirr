package com.hyrrapp.modules.jobs.authenticity.store;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.jobs.authenticity.document.RiskSnapshot;
import com.hyrrapp.modules.jobs.authenticity.enums.*;
import com.hyrrapp.modules.jobs.store.*;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.util.*;
@Component @RequiredArgsConstructor
public class RiskJsonStore {
 private final JobPostingRepository jobs;
 private final JobSnapshotCodec codec;
 private final JobAuditTrail trail;
 private final EnterpriseAuditIntegrityService audit;
 private final ObjectMapper mapper;
 public Optional<RiskSnapshot> findTopByJobIdOrderByAssessmentTimestampDesc(Long jobId) {
  return jobs.findById(jobId).filter(j -> j.getMetadata()!=null && j.getMetadata().path("latestRiskAssessment").isObject())
    .map(j -> codec.read(j.getMetadata().path("latestRiskAssessment"),RiskSnapshot.class));
 }
 @Transactional public RiskSnapshot save(RiskSnapshot value) {
  var job=jobs.findByIdForUpdate(value.getJobId()).orElseThrow(() -> new ResourceNotFoundException("Job not found"));
  if(value.getId()==null) value.setId(java.util.concurrent.ThreadLocalRandom.current().nextLong(1,1L<<53));
  var root=codec.root(job.getMetadata());root.set("latestRiskAssessment",codec.tree(value));
  job.setMetadata(root);jobs.save(job);
  trail.record("JOB_RISK","JOB",job.getId(),job.getCompanyId(),"RISK_"+value.getStatus(),value.getOverriddenBy(),value);
  return value;
 }
 public Optional<RiskSnapshot> findById(Long id) {
  // The current summary also covers IDs imported by the expand migration.
  for(int page=0;;page++) {
   var batch=jobs.findAll(PageRequest.of(page,100));
   for(var job:batch) {
    if(job.getMetadata()==null || !job.getMetadata().path("latestRiskAssessment").isObject()) continue;
    var value=codec.read(job.getMetadata().path("latestRiskAssessment"),RiskSnapshot.class);
    if(id.equals(value.getId())) return Optional.of(value);
   }
   if(!batch.hasNext()) return Optional.empty();
  }
 }
 public Page<RiskSnapshot> findFiltered(JobRiskLevel level,Boolean review,JobRiskAssessmentStatus status,Long jobId,Pageable pageable) {
  List<RiskSnapshot> selected=new ArrayList<>();long total=0;
  for(int page=0;;page++) {
   var events=audit.resourceEvents("JOB_RISK","JOB",jobId==null?null:jobId.toString(),null,PageRequest.of(page,100));
   for(var event:events) {
    RiskSnapshot value;
    try { value=codec.read(mapper.readTree(event.getMetadataJson()).path("snapshot"),RiskSnapshot.class); }
    catch(com.fasterxml.jackson.core.JsonProcessingException ex) { throw new IllegalStateException("Invalid risk history",ex); }
    if((level==null || level==value.getRiskLevel()) && (review==null || review.equals(value.getRequiresReview())) && (status==null || status==value.getStatus())) {
     if(total>=pageable.getOffset() && selected.size()<pageable.getPageSize()) selected.add(value);
     total++;
    }
   }
   if(!events.hasNext()) return new PageImpl<>(selected,pageable,total);
  }
 }
}
