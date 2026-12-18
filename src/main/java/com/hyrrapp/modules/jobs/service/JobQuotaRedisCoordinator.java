package com.hyrrapp.modules.jobs.service;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import com.hyrrapp.common.exception.BadRequestException;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Redis coordinates retries; PostgreSQL quota row locks remain authoritative. */
@Aspect @Component @RequiredArgsConstructor
public class JobQuotaRedisCoordinator {
 private final Optional<StringRedisTemplate> redis;
 private final PlatformTransactionManager transactionManager;
 @Value("${app.redis.enabled:false}") private boolean enabled;
 private static final DefaultRedisScript<Long> CLAIM=new DefaultRedisScript<>("""
  local existing=redis.call('get',KEYS[2])
  if existing then
   if existing=='DONE:'..ARGV[2] then return 0 end
   if string.sub(existing,1,5)=='DONE:' then return -2 end
   if redis.call('exists',KEYS[1])==1 then return -1 end
   redis.call('del',KEYS[2])
  end
  if not redis.call('set',KEYS[1],ARGV[1],'NX','EX',900) then return -1 end
  redis.call('set',KEYS[2],ARGV[1],'EX',86400)
  return 1
  """,Long.class);
 private static final DefaultRedisScript<Long> FINISH=new DefaultRedisScript<>("""
  if redis.call('get',KEYS[1])==ARGV[1] then redis.call('del',KEYS[1]) end
  if redis.call('get',KEYS[2])==ARGV[1] then
   if ARGV[3]=='commit' then redis.call('set',KEYS[2],'DONE:'..ARGV[2],'EX',86400)
   else redis.call('del',KEYS[2]) end
  end
  return 1
  """,Long.class);
 @Around("execution(* com.hyrrapp.modules.jobs.service.JobEntitlementService+.enforceAndConsumePostingCredit(..)) || execution(* com.hyrrapp.modules.jobs.service.JobEntitlementService+.enforceAndReserveActiveSlot(..))")
 public Object coordinate(ProceedingJoinPoint call) throws Throwable {
  if(!enabled) return call.proceed();
  Object[] args=call.getArgs();String operation=call.getSignature().getName();
  // The public compatibility overloads put jobId before actorUsername.
  if(args.length==5) args=new Object[]{args[0],args[1],args[3],args[2],args[4],"POST_JOB"};
  else if(args.length==4) args=new Object[]{args[0],args[1],args[3],args[2],null,"RESERVE_ACTIVE_SLOT"};
  String scope=args[1]!=null?"company:"+args[1]:"user:"+args[0];
  // Missing client keys are distinct operations (including create-before-ID and reopen).
  String request=args[4]==null || args[4].toString().isBlank()?UUID.randomUUID().toString():args[4].toString();
  String suffix=scope+":"+operation+":"+hash(request);
  String reservation="hirr:jobs:quota:reserve:"+suffix,idempotency="hirr:jobs:quota:idempotency:"+suffix;
  String token=UUID.randomUUID().toString(),fingerprint=hash(operation+":"+args[3]+":"+args[5]);
  var template=redis.orElseThrow();
  Long claimed=template.execute(CLAIM,List.of(reservation,idempotency),token,fingerprint);
  if(Long.valueOf(0).equals(claimed)) return null;
  if(!Long.valueOf(1).equals(claimed)) throw new BadRequestException("Quota request is in progress or conflicts with an earlier request");
  try {
   return new TransactionTemplate(transactionManager).execute(status -> {
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
     @Override public void afterCompletion(int completion) { template.execute(FINISH,List.of(reservation,idempotency),token,fingerprint,completion==STATUS_COMMITTED?"commit":"rollback"); }
    });
    try { return call.proceed(); }
    catch(RuntimeException | Error ex) { throw ex; }
    catch(Throwable ex) { throw new IllegalStateException("Quota operation failed",ex); }
   });
  } catch(RuntimeException | Error ex) {
   template.execute(FINISH,List.of(reservation,idempotency),token,fingerprint,"rollback");throw ex;
  }
 }
 private String hash(String value) {
  try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
  catch(java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
 }
}
