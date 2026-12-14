package com.hyrrapp.modules.user.store;
import com.hyrrapp.modules.jobs.store.JobAuditTrail;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
@Component @RequiredArgsConstructor
public class AlertDispatchStore {
 private final Optional<StringRedisTemplate> redis;
 private final JobAuditTrail audit;
 @Value("${app.redis.enabled:false}") private boolean enabled;
 private record Lease(String token,Instant expires) {}
 private final Map<String,Lease> local=new ConcurrentHashMap<>();
 private String key(Long user,Long alert,Long job) { return "hirr:jobs:alert:dedupe:"+user+":"+alert+":"+job; }
 public String reserve(Long user,Long alert,Long job) {
  String key=key(user,alert,job),token=UUID.randomUUID().toString();boolean acquired;
  if(enabled) acquired=Boolean.TRUE.equals(redis.orElseThrow().opsForValue().setIfAbsent(key,token,Duration.ofHours(24)));
  else { local.entrySet().removeIf(e -> e.getValue().expires().isBefore(Instant.now()));acquired=local.putIfAbsent(key,new Lease(token,Instant.now().plus(Duration.ofHours(24))))==null; }
  if(!acquired) return null;
  if(TransactionSynchronizationManager.isSynchronizationActive()) TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
   @Override public void afterCompletion(int status) { if(status!=STATUS_COMMITTED) release(user,alert,job,token); }
  });
  return token;
 }
 public void release(Long user,Long alert,Long job,String token) {
  String key=key(user,alert,job);
  if(enabled) redis.orElseThrow().execute(new DefaultRedisScript<Long>("if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('del',KEYS[1]) end return 0",Long.class),List.of(key),token);
  else local.computeIfPresent(key,(k,v) -> v.token().equals(token)?null:v);
 }
 public void delivered(Long user,Long alert,Long job) {
  audit.record("JOB_ALERT","USER",user,null,"JOB_ALERT_DELIVERED",null,Map.of("userId",user,"alertId",alert,"jobId",job));
 }
 public boolean wasDelivered(Long user,Long alert,Long job) {
  String key=key(user,alert,job);
  if(enabled) return Boolean.TRUE.equals(redis.orElseThrow().hasKey(key));
  var lease=local.get(key);return lease!=null && lease.expires().isAfter(Instant.now());
 }
}
