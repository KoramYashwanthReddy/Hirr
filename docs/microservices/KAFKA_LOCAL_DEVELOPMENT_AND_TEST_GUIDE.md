# KAFKA LOCAL DEVELOPMENT & TEST GUIDE

## Module 20: Local Environment Setup, Docker Compose & Testing

---

## 1. Local KRaft Kafka Container

HirrApp provides an isolated single-node Kafka broker running in KRaft mode (no ZooKeeper dependency):

```bash
docker-compose -f docker-compose.microservices.yml up -d kafka-services
```

* **Local Port:** `127.0.0.1:9094`
* **Internal Docker Port:** `kafka-services:9092`
* **Network:** `hyrrapp-ms-net`

---

## 2. Running Verification Tests

```bash
.\mvnw.cmd test -Dtest=Module20KafkaPlatformArchitectureTest
```

Verifies topic naming grammar, producer/consumer durability defaults, provisioning plans, health actuator, and database port 5432 safety.\n