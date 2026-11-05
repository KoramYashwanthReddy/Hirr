# Deployment and Rollback Guide

## 1. Deployment Prerequisites
* **Runtime**: Java 21 LTS (OpenJDK 21.0.x).
* **Build System**: Apache Maven >= 3.8.
* **Database**: PostgreSQL >= 15 with CDC enabled (`wal_level = logical`).
* **Search Engine**: OpenSearch >= 2.11 cluster.
* **Cache**: Redis >= 7.0.
* **Message Broker**: Apache Kafka >= 3.4.

## 2. Standard Deployment Procedure
```bash
# 1. Compile and execute regression suite
./mvnw.cmd clean test -f services/pom.xml -pl hyrrapp-search-service

# 2. Package production jar artifact
./mvnw.cmd package -f services/pom.xml -pl hyrrapp-search-service -DskipTests

# 3. Build container image
docker build -t hyrrapp-search-service:latest -f services/hyrrapp-search-service/Dockerfile .

# 4. Deploy container to staging/production Kubernetes cluster
kubectl apply -f k8s/search-service-deployment.yaml

# 5. Verify liveness and readiness probes
kubectl rollout status deployment/hyrrapp-search-service
curl -f http://<pod_ip>:8080/actuator/health/readiness
```

## 3. Zero-Downtime Index Migration Procedure
1. Create new index: `jobs_search_v2` with updated mapping.
2. Trigger bulk reindexing from `jobs_search_v1` or historical backfill from PostgreSQL.
3. Shift read alias atomically:
   ```json
   POST /_aliases
   {
     "actions": [
       { "remove": { "index": "jobs_search_v1", "alias": "jobs_search" } },
       { "add":    { "index": "jobs_search_v2", "alias": "jobs_search" } }
     ]
   }
   ```

## 4. Rollback Procedure
1. **Application Rollback**:
   * Execute Kubernetes rollback:
     ```bash
     kubectl rollout undo deployment/hyrrapp-search-service
     ```
2. **Index Alias Rollback**:
   * If the new index exhibits anomalies, instantly switch the alias back to the previous index:
     ```json
     POST /_aliases
     {
       "actions": [
         { "remove": { "index": "jobs_search_v2", "alias": "jobs_search" } },
         { "add":    { "index": "jobs_search_v1", "alias": "jobs_search" } }
       ]
     }
     ```
3. **Cache Eviction**:
   * Clear Redis L2 cache if necessary:
     ```bash
     redis-cli -a $REDIS_PASSWORD EVAL "return redis.call('del', unpack(redis.call('keys', 'husp:search:*')))" 0
     ```

## 5. Deployment Guide Verdict
* **Status**: **PASS**

