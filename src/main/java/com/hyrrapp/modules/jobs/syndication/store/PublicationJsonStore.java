package com.hyrrapp.modules.jobs.syndication.store;
import com.hyrrapp.modules.jobs.syndication.document.SyndicationSnapshot;
import com.hyrrapp.modules.jobs.store.*;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
@Component @RequiredArgsConstructor
public class PublicationJsonStore {
 private final JobPostingRepository jobs;
 private final JobSnapshotCodec codec;
 private final JobAuditTrail audit;
 public List<SyndicationSnapshot> findByJobId(Long id) {
  return jobs.findById(id).map(j -> {
   List<SyndicationSnapshot> result=new ArrayList<>();
   if(j.getDistributionConfig()!=null) j.getDistributionConfig().path("publications").forEach(n -> result.add(codec.read(n,SyndicationSnapshot.class)));
   return result;
  }).orElse(List.of());
 }
 public Optional<SyndicationSnapshot> findByJobIdAndProvider(Long id,String provider) {
  return findByJobId(id).stream().filter(p -> provider.equals(p.getProvider())).findFirst();
 }
 @Transactional public SyndicationSnapshot save(SyndicationSnapshot value) {
  var job=jobs.findByIdForUpdate(value.getJobId()).orElseThrow(() -> new ResourceNotFoundException("Job not found"));
  if(!Objects.equals(job.getCompanyId(),value.getCompanyId())) throw new ResourceNotFoundException("Job not found");
  if(value.getId()==null) value.setId(java.util.concurrent.ThreadLocalRandom.current().nextLong(1,1L<<53));
  if(value.getCreatedAt()==null) value.setCreatedAt(LocalDateTime.now());
  value.setUpdatedAt(LocalDateTime.now());
  var root=codec.root(job.getDistributionConfig());var entries=root.withArray("publications");
  for(int i=entries.size()-1;i>=0;i--) if(value.getProvider().equals(entries.get(i).path("provider").asText())) entries.remove(i);
  entries.add(codec.tree(value));job.setDistributionConfig(root);jobs.save(job);
  audit.record("JOB_SYNDICATION","JOB",job.getId(),job.getCompanyId(),"SYNDICATION_"+value.getStatus(),null,value);
  return value;
 }
}
