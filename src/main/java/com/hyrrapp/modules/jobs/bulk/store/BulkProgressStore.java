package com.hyrrapp.modules.jobs.bulk.store;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.jobs.bulk.document.BulkProgress;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobBatchStatus;
import com.hyrrapp.modules.jobs.store.JobAuditTrail;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
@Component @RequiredArgsConstructor
public class BulkProgressStore {
 private final Optional<StringRedisTemplate> redis;
 private final ObjectMapper mapper;
 private final JobAuditTrail audit;
 @Value("${app.redis.enabled:false}") private boolean enabled;
 private record Entry(String json,Instant expires) {}
 private final Map<String,Entry> local=new ConcurrentHashMap<>();
 private String key(Long companyId,Long userId,String reference) {
  return "hirr:jobs:bulk:"+(companyId==null?"user-"+userId:companyId)+":"+reference+":progress";
 }
 public BulkProgress save(BulkProgress value) {
  if(value.getId()==null) value.setId(java.util.concurrent.ThreadLocalRandom.current().nextLong(1,1L<<53));
  String key=key(value.getCompanyId(),value.getUserId(),value.getBatchReference());
  try {
   String json=mapper.writeValueAsString(value);
   if(enabled) redis.orElseThrow().opsForValue().set(key,json,Duration.ofHours(24));
   else { local.entrySet().removeIf(e -> e.getValue().expires().isBefore(Instant.now()));local.put(key,new Entry(json,Instant.now().plus(Duration.ofHours(24)))); }
  } catch(com.fasterxml.jackson.core.JsonProcessingException ex) { throw new IllegalStateException("Invalid bulk progress",ex); }
  if(value.getStatus()==BulkJobBatchStatus.COMPLETED || value.getStatus()==BulkJobBatchStatus.COMPLETED_WITH_ERRORS || value.getStatus()==BulkJobBatchStatus.FAILED) {
   Map<String,Object> summary=new LinkedHashMap<>();summary.put("batchReference",value.getBatchReference());summary.put("status",value.getStatus());
   summary.put("totalRows",value.getTotalRows());summary.put("successRows",value.getSuccessRows());summary.put("failedRows",value.getFailedRows());summary.put("skippedRows",value.getSkippedRows());
   audit.record("JOB_BULK","BULK_BATCH",value.getBatchReference(),value.getCompanyId(),"BULK_"+value.getStatus(),value.getActorEmail(),summary);
  }
  return value;
 }
 public Optional<BulkProgress> findByBatchReference(String reference,Long companyId,Long userId) {
  String key=key(companyId,userId,reference);String json;
  if(enabled) json=redis.orElseThrow().opsForValue().get(key);
  else { var entry=local.get(key);json=entry!=null && entry.expires().isAfter(Instant.now())?entry.json():null; }
  try { return json==null?Optional.empty():Optional.of(mapper.readValue(json,BulkProgress.class)); }
  catch(com.fasterxml.jackson.core.JsonProcessingException ex) { throw new IllegalStateException("Invalid bulk progress",ex); }
 }
}
