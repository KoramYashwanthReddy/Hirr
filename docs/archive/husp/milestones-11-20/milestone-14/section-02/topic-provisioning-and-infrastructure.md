# Module 14 — Topic Provisioning and Infrastructure Governance

## 1. Topic Provisioning Model
Topic provisioning in HUSP adheres to an infrastructure-as-code and non-destructive application initialization model.

Implemented in [`JobSearchKafkaTopicConfig.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-jobs-service/src/main/java/com/hyrrapp/jobs/kafka/JobSearchKafkaTopicConfig.java).

---

## 2. Declarative Topic Definitions

### 2.1 Jobs Search Topic (`husp.events.jobs.v1`)
```java
@Bean
public NewTopic jobSearchEventsTopic() {
    return TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS)
            .partitions(properties.getDefaultPartitions())
            .replicas(properties.getDefaultReplicationFactor())
            .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
            .config(TopicConfig.RETENTION_MS_CONFIG, "604800000") // 7 days
            .build();
}
```

### 2.2 Dead-Letter Topic (`husp.events.jobs.v1.dlt`)
```java
@Bean
public NewTopic jobSearchEventsDltTopic() {
    return TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT)
            .partitions(properties.getDefaultPartitions())
            .replicas(properties.getDefaultReplicationFactor())
            .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
            .config(TopicConfig.RETENTION_MS_CONFIG, "1209600000") // 14 days
            .build();
}
```

---

## 3. Operational Safety Rules

### 3.1 Non-Destructive Startup
* Spring's `KafkaAdmin` only creates topics that do not already exist on the broker.
* It **never deletes, recreates, or truncates** existing topics.
* `admin.setFatalIfBrokerNotAvailable(false)` ensures that if a microservice starts in an environment where Kafka is temporarily unavailable or during offline unit testing, the application context starts cleanly without crashing.

### 3.2 Topology and Replication Differences
* **Development / Docker Compose**:
  * 1 broker node (`kafka-services` port 9094).
  * `partitions: 1`
  * `replication-factor: 1`
  * `min.insync.replicas: 1`
* **Production Cluster**:
  * Minimum 3 broker nodes across availability zones.
  * `partitions: 3` (or higher based on throughput)
  * `replication-factor: 3`
  * `min.insync.replicas: 2`
  * Controlled via externalized properties: `husp.kafka.default-partitions` and `husp.kafka.default-replication-factor`.

---

## 4. Docker Compose Integration
As verified in `docker-compose.microservices.yml`:
* **Broker Service**: `kafka-services` running Confluent Kafka 7.6.0 in KRaft mode.
* **Environment Variables**:
  * `KAFKA_PROCESS_ROLES: 'broker,controller'`
  * `KAFKA_NODE_ID: 1`
  * `KAFKA_LISTENERS: 'PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:29093,EXTERNAL://0.0.0.0:9094'`
  * `KAFKA_ADVERTISED_LISTENERS: 'PLAINTEXT://kafka-services:9092,EXTERNAL://localhost:9094'`
  * `KAFKA_CONTROLLER_QUORUM_VOTERS: '1@kafka-services:29093'`
* **Health Check**: Automated periodic test via `kafka-topics --bootstrap-server localhost:9092 --list`.

