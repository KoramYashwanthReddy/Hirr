package com.hyrrapp.modules.jobs.service;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.*;
@Component @RequiredArgsConstructor @Slf4j
public class JobViewCounter {
 private final Optional<StringRedisTemplate> redis;
 private final JobPostingRepository jobs;
 @Value("${app.redis.enabled:false}") private boolean enabled;
 private static final String PREFIX="hirr:jobs:views:delta:";
 @Async public void increment(Long jobId) {
  try {
   if(enabled) redis.orElseThrow().execute(new DefaultRedisScript<Long>("local n=redis.call('incr',KEYS[1]); redis.call('expire',KEYS[1],86400); return n",Long.class),List.of(PREFIX+jobId));
   else jobs.incrementViewsCount(jobId);
  } catch(RuntimeException ex) { log.warn("Job view increment unavailable for {}",jobId); }
 }
 @Scheduled(fixedDelayString="${hyrrapp.jobs.views.flush-ms:30000}")
 public void flush() {
  if(!enabled) return;
  var template=redis.orElseThrow();
  try(var cursor=template.scan(ScanOptions.scanOptions().match(PREFIX+"*").count(100).build())) {
   int processed=0;
   while(cursor.hasNext() && processed++<500) {
    String key=cursor.next();
    Long delta=template.execute(new DefaultRedisScript<Long>("local n=tonumber(redis.call('get',KEYS[1]) or '0'); if n>0 then redis.call('set',KEYS[1],'0','EX',86400) end return n",Long.class),List.of(key));
    if(delta==null || delta<=0) continue;
    try { jobs.addViewsCount(Long.valueOf(key.substring(PREFIX.length())),delta); }
    catch(RuntimeException ex) { template.opsForValue().increment(key,delta);template.expire(key,Duration.ofHours(24));log.warn("Restored unflushed job views for {}",key); }
   }
  } catch(RuntimeException ex) { log.warn("Job view flush unavailable",ex); }
 }
}
