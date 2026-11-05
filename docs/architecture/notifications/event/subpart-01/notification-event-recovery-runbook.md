# HirrApp Notification Service — Event Recovery, Outbox & Consumer Reconciliation Runbook

## 1. Event Pipeline Architecture
The notification platform utilizes a reliable event processing pipeline designed for high availability and cross-region resilience:
- **Transactional Outbox**: Events emitted by domain microservices (Application Service, Auth Service, Billing Service) are written to local transactional outbox tables in the same ACID transaction as the domain state.
- **Outbox Relay**: Dequeues unpublished outbox events and dispatches them to the regional messaging bus (Kafka or Redis Streams).
- **Idempotent Consumer Inbox**: Consuming notification workers record incoming event message IDs in the consumer inbox before processing business side-effects.

## 2. Cross-Region Event Recovery Challenges
During a regional disaster or unexpected failover:
1. **In-Flight Messages**: Events published to the primary message broker right before a partition may not have replicated to the standby region broker.
2. **Replay & Duplication**: Resuming consumers against an older offset or replaying outbox tables will produce duplicate events.
3. **Partition Lag**: Asynchronous outbox polling may lag behind the database commit timestamp.

## 3. Operational Recovery Procedure

### Phase 1: Halt Event Ingestion in Failed Region
```bash
# Verify fencing active to halt local outbox publishers
curl -X POST https://notification.hyrrapp.com/api/admin/regional-resilience/fence \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -d '{"regionId":"us-east-1","fenced":true,"actor":"sre-lead","reason":"Halting event publishing during regional failover"}'
```

### Phase 2: Promote Standby Consumer Groups
1. On the standby broker (`us-west-2`), inspect current consumer group lag:
   ```bash
   kafka-consumer-groups.sh --bootstrap-server kafka.us-west-2:9092 --describe --group notification-delivery-consumers
   ```
2. Enable worker processing in standby region:
   ```bash
   curl -X POST https://notification-west.hyrrapp.com/api/admin/observability/recovery/mode \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -d "mode=NORMAL&actor=sre-lead&reason=Enabling consumer workers in promoted region"
   ```

### Phase 3: Idempotent Delivery Reconciliation
To resolve any messages that were in state `SENDING` or `PROCESSING` at the moment of cutover:
```bash
curl -X POST https://notification-west.hyrrapp.com/api/admin/observability/recovery/reconcile \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -d "batchSize=500&staleProcessingThresholdMinutes=15"
```
The reconciliation service inspects external provider delivery logs (SendGrid message IDs, SES message IDs) and transitions orphaned records to either `DELIVERED` or `FAILED_PERMANENT` without creating duplicate emails.

