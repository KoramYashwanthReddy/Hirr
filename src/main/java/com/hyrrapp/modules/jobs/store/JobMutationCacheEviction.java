package com.hyrrapp.modules.jobs.store;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
/** Covers repository mutations in lifecycle, moderation and JSONB stores after commit. */
@Aspect @Component @RequiredArgsConstructor
public class JobMutationCacheEviction {
 private final ObjectProvider<CacheInvalidationService> caches;
 @AfterReturning("execution(* org.springframework.data.repository.Repository+.*(..)) && this(com.hyrrapp.modules.superadmin.repository.JobPostingRepository)")
 public void afterMutation(JoinPoint call) {
  String name=call.getSignature().getName();
  if(!name.startsWith("save") && !name.startsWith("delete")) return;
  var cache=caches.getIfAvailable();if(cache==null || call.getArgs().length==0) return;
  Object value=call.getArgs()[0];
  if(value instanceof JobPosting job) cache.invalidateJobCache(job.getCompanyId(),job.getId());
  else if(value instanceof Long id) cache.invalidateJobCache(null,id);
  else if(value instanceof Iterable<?> values) for(Object item:values) if(item instanceof JobPosting job) cache.invalidateJobCache(job.getCompanyId(),job.getId());
 }
}
