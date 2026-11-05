# Service Runtime Template & Adoption Guide

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Audience:** Platform Engineers, Backend Developers, and DevOps  

---

## 1. Purpose and Philosophy

This guide provides a step-by-step developer runbook for scaffolding and configuring new microservices extracted during future phases (e.g. Identity, Profile, Company, Job, Application).

**Guiding Rule:** **Do NOT create empty microservice projects in advance.** When a module calls for service extraction (e.g. Module 10 for Member Profile Service), developers must follow this template guide to instantiate a fully compliant service skeleton.

---

## 2. Canonical Reference Service

The canonical reference implementation for a database-backed HirrApp microservice is:
* **Canonical Example:** `services/hyrrapp-billing-service` (or `services/hyrrapp-notification-service`)
* **Stateless Example:** `services/hyrrapp-gateway`

Inspect these services in the repository for real, running, and tested implementations.

---

## 3. Step-by-Step New Service Adoption Runbook

### Step 1: Register Module in Parent POM (`services/pom.xml`)
Add the new service artifact to the `<modules>` list in `services/pom.xml`:
```xml
<modules>
    <module>hyrrapp-common</module>
    <module>hyrrapp-gateway</module>
    <module>hyrrapp-notification-service</module>
    <module>hyrrapp-billing-service</module>
    <module>hyrrapp-<domain>-service</module>
</modules>
```

### Step 2: Create Child `pom.xml` (`services/hyrrapp-<domain>-service/pom.xml`)
Use the established dependency template:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.hyrrapp.services</groupId>
        <artifactId>hyrrapp-services-aggregator</artifactId>
        <version>0.0.1-SNAPSHOT</version>
        <relativePath>../pom.xml</relativePath>
    </parent>

    <artifactId>hyrrapp-<domain>-service</artifactId>
    <packaging>jar</packaging>

    <name>HirrApp <Domain> Service</name>
    <description>Independently deployable <Domain> microservice</description>

    <dependencies>
        <dependency>
            <groupId>com.hyrrapp.services</groupId>
            <artifactId>hyrrapp-common</artifactId>
            <version>0.0.1-SNAPSHOT</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webmvc</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-health</artifactId>
            <version>4.1.1</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <scope>provided</scope>
        </dependency>
        <dependency>
            <groupId>com.h2database</groupId>
            <artifactId>h2</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

### Step 3: Implement Main Application Runner
Place the entry point in `src/main/java/com/hyrrapp/<domain>/<Domain>ServiceApplication.java`:
```java
package com.hyrrapp.<domain>;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@ComponentScan(basePackages = {"com.hyrrapp.<domain>", "com.hyrrapp.common"})
public class DomainServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DomainServiceApplication.class, args);
    }
}
```

### Step 4: Add Base & Production Configuration Manifests
Create:
1. `src/main/resources/application.yaml` (with `server.shutdown: graceful`, probes enabled, and default port).
2. `src/main/resources/application-prod.yaml` (with `show-details: when_authorized`, strict env vars, and PostgreSQL driver).

### Step 5: Verify Build & Tests Locally
Run the Maven reactor test command:
```powershell
.\mvnw.cmd -f services/pom.xml test
```
Confirm zero failures and that in-memory databases are utilized during tests.
