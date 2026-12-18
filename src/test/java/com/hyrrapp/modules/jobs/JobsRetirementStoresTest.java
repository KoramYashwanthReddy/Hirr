package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.jobs.store.*;
import com.hyrrapp.modules.jobs.syndication.document.SyndicationSnapshot;
import com.hyrrapp.modules.jobs.syndication.store.PublicationJsonStore;
import com.hyrrapp.modules.jobs.authenticity.document.RiskSnapshot;
import com.hyrrapp.modules.jobs.authenticity.store.RiskJsonStore;
import com.hyrrapp.modules.jobs.bulk.document.*;
import com.hyrrapp.modules.jobs.bulk.enums.*;
import com.hyrrapp.modules.jobs.bulk.store.BulkProgressStore;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.store.AlertDispatchStore;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.*;
import java.time.Duration;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class JobsRetirementStoresTest {
 private final ObjectMapper mapper=new ObjectMapper().registerModule(new JavaTimeModule());
 private final JobPostingRepository jobs=mock(JobPostingRepository.class);
 private final JobAuditTrail trail=mock(JobAuditTrail.class);
 private final JobSnapshotCodec codec=new JobSnapshotCodec(mapper);

 @Test void syndicationReadsSqlBackfillAndPreservesUnrelatedConfiguration() throws Exception {
  var job=JobPosting.builder().id(4L).companyId(8L).build();
  job.setDistributionConfig(mapper.readTree("{\"enabled\":true,\"publications\":[{\"id\":15,\"job_id\":4,\"company_id\":8,\"provider\":\"GOOGLE_JOBS\",\"retry_count\":2}]}"));
  when(jobs.findById(4L)).thenReturn(Optional.of(job));when(jobs.findByIdForUpdate(4L)).thenReturn(Optional.of(job));
  var store=new PublicationJsonStore(jobs,codec,trail);
  var value=store.findByJobIdAndProvider(4L,"GOOGLE_JOBS").orElseThrow();
  assertThat(value.getRetryCount()).isEqualTo(2);value.setStatus("REMOVED");store.save(value);
  assertThat(job.getDistributionConfig().path("enabled").asBoolean()).isTrue();
  assertThat(job.getDistributionConfig().path("publications")).hasSize(1);
  verify(trail).record(eq("JOB_SYNDICATION"),eq("JOB"),eq(4L),eq(8L),eq("SYNDICATION_REMOVED"),isNull(),same(value));
 }
 @Test void syndicationRejectsMismatchedCompany() {
  when(jobs.findByIdForUpdate(4L)).thenReturn(Optional.of(JobPosting.builder().id(4L).companyId(8L).build()));
  var store=new PublicationJsonStore(jobs,codec,trail);
  assertThatThrownBy(() -> store.save(SyndicationSnapshot.builder().jobId(4L).companyId(9L).build())).isInstanceOf(com.hyrrapp.common.exception.ResourceNotFoundException.class);
  verifyNoInteractions(trail);
 }
 @Test void riskStoresLatestSnapshotAndAppendsEveryEvaluation() throws Exception {
  var job=JobPosting.builder().id(4L).companyId(8L).build();job.setMetadata(mapper.readTree("{\"other\":true}"));
  when(jobs.findByIdForUpdate(4L)).thenReturn(Optional.of(job));when(jobs.findById(4L)).thenReturn(Optional.of(job));
  var store=new RiskJsonStore(jobs,codec,trail,mock(EnterpriseAuditIntegrityService.class),mapper);
  var first=RiskSnapshot.builder().jobId(4L).riskScore(80).build();store.save(first);
  var second=RiskSnapshot.builder().jobId(4L).riskScore(10).build();store.save(second);
  assertThat(store.findTopByJobIdOrderByAssessmentTimestampDesc(4L).orElseThrow().getRiskScore()).isEqualTo(10);
  assertThat(job.getMetadata().path("other").asBoolean()).isTrue();
  verify(trail,times(2)).record(eq("JOB_RISK"),eq("JOB"),eq(4L),eq(8L),anyString(),isNull(),any());
 }
 @Test void bulkRedisDocumentIncludesRowErrorsAndExpiresAfterOneDay() throws Exception {
  var redis=mock(StringRedisTemplate.class);ValueOperations<String,String> values=mock(ValueOperations.class);when(redis.opsForValue()).thenReturn(values);
  var store=new BulkProgressStore(Optional.of(redis),mapper,trail);ReflectionTestUtils.setField(store,"enabled",true);
  var batch=BulkProgress.builder().companyId(8L).userId(1L).batchReference("batch-a").status(BulkJobBatchStatus.PROCESSING).build();
  batch.getRows().add(BulkRowProgress.builder().rowNumber(1).validationErrorsJson("[\"Title required\"]").build());store.save(batch);
  var capture=org.mockito.ArgumentCaptor.forClass(String.class);
  verify(values).set(eq("hirr:jobs:bulk:8:batch-a:progress"),capture.capture(),eq(Duration.ofHours(24)));
  assertThat(mapper.readTree(capture.getValue()).path("rows").get(0).path("validationErrorsJson").asText()).contains("Title required");
  when(values.get("hirr:jobs:bulk:8:batch-a:progress")).thenReturn(capture.getValue());
  assertThat(store.findByBatchReference("batch-a",8L,1L)).isPresent();
  assertThat(store.findByBatchReference("batch-a",9L,1L)).isEmpty();
  verifyNoInteractions(trail);
  batch.setStatus(BulkJobBatchStatus.FAILED);store.save(batch);
  verify(trail).record(eq("JOB_BULK"),eq("BULK_BATCH"),eq("batch-a"),eq(8L),eq("BULK_FAILED"),isNull(),any());
 }
 @Test void alertReservationIsAtomicAndUsesUserScopedOneDayLease() {
  var redis=mock(StringRedisTemplate.class);ValueOperations<String,String> values=mock(ValueOperations.class);when(redis.opsForValue()).thenReturn(values);
  when(values.setIfAbsent(eq("hirr:jobs:alert:dedupe:1:2:3"),anyString(),eq(Duration.ofHours(24)))).thenReturn(true,false);
  var store=new AlertDispatchStore(Optional.of(redis),trail);ReflectionTestUtils.setField(store,"enabled",true);
  assertThat(store.reserve(1L,2L,3L)).isNotNull();assertThat(store.reserve(1L,2L,3L)).isNull();
 }
 @Test void alertRollbackReleasesOnlyItsOwnLease() {
  var store=new AlertDispatchStore(Optional.empty(),trail);
  TransactionSynchronizationManager.initSynchronization();
  try {
   String token=store.reserve(1L,2L,3L);store.release(1L,2L,3L,"foreign-token");
   assertThat(store.wasDelivered(1L,2L,3L)).isTrue();
   TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
   assertThat(store.wasDelivered(1L,2L,3L)).isFalse();assertThat(store.reserve(1L,2L,3L)).isNotEqualTo(token);
  } finally { TransactionSynchronizationManager.clearSynchronization(); }
 }
}
