package com.hyrrapp.config.docker;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Automated pre-Spring Boot Docker Compose lifecycle orchestrator.
 *
 * <p>Runs before {@code SpringApplication.run(...)} so IDE and Maven launches
 * automatically start Docker Desktop (when needed), synchronize {@code .env}
 * credentials (including fixing Redis {@code WRONGPASS} mismatches in local dev),
 * start only required infrastructure and/or microservice containers for the active
 * profile, and wait for health checks without disturbing existing databases or volumes.
 */
@Slf4j
public final class DockerLifecycleBootstrap {

    private static final Duration HEALTH_WAIT_TIMEOUT = Duration.ofSeconds(180);
    private static final Duration COMPOSE_UP_TIMEOUT = Duration.ofMinutes(10);
    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);
    private static final int COMPOSE_MAX_ATTEMPTS = 2;
    private static final Object JVM_LOCK = new Object();
    private static volatile boolean shutdownHookRegistered = false;

    private DockerLifecycleBootstrap() {}

    public static void main(String[] args) {
        ensureInfrastructureReady(args);
    }

    public static void ensureInfrastructureReady(String[] args) {
        synchronized (JVM_LOCK) {
            Path workDir = Path.of("").toAbsolutePath();
            Path envPath = workDir.resolve(".env");
            Map<String, String> dotEnv = DotEnvLoader.load(envPath);
            DotEnvLoader.synchronizeSystemProperties(dotEnv);

            String autoStart = DotEnvLoader.resolve(
                    "hyrrapp.docker.auto-start.enabled",
                    dotEnv,
                    DotEnvLoader.resolve("HYRRAPP_DOCKER_AUTO_START", dotEnv, "true")
            );
            if (!"true".equalsIgnoreCase(autoStart)) {
                log.debug("[DockerLifecycle] Automated Docker startup disabled via configuration.");
                return;
            }

            Set<String> profiles = resolveActiveProfiles(args, dotEnv);
            if (profiles.contains("prod") || profiles.contains("test")) {
                log.info("[DockerLifecycle] Skipping automated Docker Compose startup for profile(s) {}.", profiles);
                return;
            }

            boolean localDev = isLocalDevelopmentProfile(profiles);
            boolean isFullMicroservices = profiles.contains("microservices-full")
                    || (profiles.contains("microservices") && "true".equalsIgnoreCase(
                    DotEnvLoader.resolve("hyrrapp.docker.microservices.include-apps", dotEnv, "false")));
            boolean isMicroservices = isFullMicroservices || profiles.contains("microservices");

            Path composeFile = workDir.resolve(isMicroservices ? "docker-compose.microservices.yml" : "docker-compose.yml");
            if (!Files.isRegularFile(composeFile)) {
                log.debug("[DockerLifecycle] Compose file not found at {}; skipping.", composeFile);
                return;
            }
            List<Path> composeFiles = resolveComposeFiles(workDir, isMicroservices, localDev);

            Map<String, String> composeEnv = buildComposeEnvironment(dotEnv, localDev);

            withProcessLock(workDir, () -> {
                if (!DockerDesktopManager.ensureDockerDaemonRunning()) {
                    return;
                }

                registerShutdownHook(composeFiles, composeEnv);

                if (isMicroservices) {
                    ensureMicroservicesInfrastructure(composeFiles, composeEnv, isFullMicroservices, workDir);
                } else {
                    ensureMonolithInfrastructure(composeFiles, composeEnv, localDev);
                }
            });
        }
    }

    static List<Path> resolveComposeFiles(Path workDir, boolean isMicroservices, boolean localDev) {
        List<Path> files = new ArrayList<>();
        files.add(workDir.resolve(isMicroservices ? "docker-compose.microservices.yml" : "docker-compose.yml"));
        if (isMicroservices && localDev) {
            Path devOverride = workDir.resolve("docker-compose.microservices.dev.yml");
            if (Files.isRegularFile(devOverride)) {
                files.add(devOverride);
            }
        }
        return files;
    }

    static boolean isLocalDevelopmentProfile(Set<String> profiles) {
        return profiles != null && !profiles.contains("prod") && !profiles.contains("staging") && !profiles.contains("test");
    }

    static Map<String, String> buildComposeEnvironment(Map<String, String> dotEnv, boolean localDev) {
        Map<String, String> merged = new LinkedHashMap<>();
        if (dotEnv != null) {
            merged.putAll(dotEnv);
        }
        // Restrict insecure OpenSearch settings strictly to local development
        if (localDev) {
            merged.putIfAbsent("OPENSEARCH_DISABLE_SECURITY_PLUGIN", "true");
            merged.putIfAbsent("OPENSEARCH_DISABLE_INSTALL_DEMO_CONFIG", "true");
        } else {
            merged.put("OPENSEARCH_DISABLE_SECURITY_PLUGIN", "false");
            merged.put("OPENSEARCH_DISABLE_INSTALL_DEMO_CONFIG", "false");
        }
        return merged;
    }

    static Set<String> resolveActiveProfiles(String[] args, Map<String, String> dotEnv) {
        String raw = null;
        if (args != null) {
            for (String arg : args) {
                if (arg != null && arg.startsWith("--spring.profiles.active=")) {
                    raw = arg.substring("--spring.profiles.active=".length());
                }
            }
        }
        if (raw == null || raw.isBlank()) {
            raw = DotEnvLoader.resolve("spring.profiles.active", dotEnv,
                    DotEnvLoader.resolve("SPRING_PROFILES_ACTIVE", dotEnv, "default"));
        }
        return Set.copyOf(Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList());
    }

    private static void ensureMonolithInfrastructure(List<Path> composeFiles, Map<String, String> dotEnv, boolean localDev) {
        String dbHost = DotEnvLoader.resolve("DB_HOST", dotEnv, "localhost");
        int dbPort = parsePort(DotEnvLoader.resolve("DB_PORT", dotEnv, "5432"), 5432);
        int composePgPort = parsePort(DotEnvLoader.resolve("POSTGRES_HOST_PORT", dotEnv, "5434"), 5434);
        boolean redisEnabled = "true".equalsIgnoreCase(DotEnvLoader.resolve("REDIS_ENABLED", dotEnv, "false"));
        String redisHost = DotEnvLoader.resolve("REDIS_HOST", dotEnv, "localhost");
        int redisPort = parsePort(DotEnvLoader.resolve("REDIS_PORT", dotEnv, "6379"), 6379);
        String redisPassword = DotEnvLoader.resolve("REDIS_PASSWORD", dotEnv, "");

        List<String> servicesToStart = new ArrayList<>();
        List<String> containersToWait = new ArrayList<>();

        // 1. PostgreSQL: preserve existing local PostgreSQL if already listening on DB_PORT
        if (isContainerRunning("hyrrapp-postgres")) {
            log.debug("[DockerLifecycle] Container hyrrapp-postgres is already running.");
            containersToWait.add("hyrrapp-postgres");
        } else if (isLocalHost(dbHost) && isTcpPortReachable(dbHost, dbPort, 600)) {
            log.info("[DockerLifecycle] PostgreSQL already reachable at {}:{} — preserving existing database instance.", dbHost, dbPort);
        } else if (!isTcpPortReachable("127.0.0.1", composePgPort, 400)) {
            servicesToStart.add("postgres");
            containersToWait.add("hyrrapp-postgres");
        } else {
            log.warn("[DockerLifecycle] Port {} is already in use by another process; skipping hyrrapp-postgres startup.", composePgPort);
        }

        // 2. Redis: start if enabled, and auto-heal WRONGPASS mismatches against .env (local dev only)
        if (redisEnabled) {
            if (isContainerRunning("hyrrapp-redis")) {
                if (verifyRedisAuth("hyrrapp-redis", redisPassword)) {
                    log.debug("[DockerLifecycle] Container hyrrapp-redis is running and credentials match.");
                    containersToWait.add("hyrrapp-redis");
                } else if (localDev) {
                    log.warn("[DockerLifecycle] Redis credential mismatch detected on hyrrapp-redis (WRONGPASS). Recreating redis container in local dev to synchronize with .env (data volume preserved)...");
                    runComposeWithRetry(composeFiles, dotEnv, List.of("up", "-d", "--force-recreate", "--no-deps", "redis"));
                    containersToWait.add("hyrrapp-redis");
                } else {
                    log.warn("[DockerLifecycle] Redis credential mismatch detected on hyrrapp-redis; automatic recreation is disabled outside local development.");
                }
            } else if (isLocalHost(redisHost) && isTcpPortReachable(redisHost, redisPort, 600)) {
                log.info("[DockerLifecycle] External Redis instance already listening on {}:{}; skipping hyrrapp-redis container.", redisHost, redisPort);
            } else {
                servicesToStart.add("redis");
                containersToWait.add("hyrrapp-redis");
            }
        }

        if (!servicesToStart.isEmpty()) {
            log.info("[DockerLifecycle] Starting infrastructure service(s): {}", servicesToStart);
            List<String> upArgs = new ArrayList<>(List.of("up", "-d", "--no-deps"));
            upArgs.addAll(servicesToStart);
            if (!runComposeWithRetry(composeFiles, dotEnv, upArgs)) {
                return;
            }
        }

        for (String container : containersToWait) {
            waitForContainerHealthy(container);
        }
    }

    private static void ensureMicroservicesInfrastructure(
            List<Path> composeFiles,
            Map<String, String> composeEnv,
            boolean includeApps,
            Path workDir
    ) {
        // Stage 1: Core Infrastructure
        List<ServiceSpec> infraSpecs = List.of(
                new ServiceSpec("postgres-services", "hyrrapp-services-postgres", 5433),
                new ServiceSpec("redis-services", "hyrrapp-services-redis", 6380),
                new ServiceSpec("kafka-services", "hyrrapp-services-kafka", 9094),
                new ServiceSpec("opensearch-services", "hyrrapp-services-opensearch", 9200)
        );
        startAndWaitSpecs(composeFiles, composeEnv, infraSpecs, "Stage 1: microservices infrastructure", false);

        if (!includeApps) {
            return;
        }

        ensureMicroserviceJarsBuilt(workDir);
        ensureServiceDatabasesAndUsers(composeEnv);

        // Stage 2: Core Backend (runs Flyway schema migrations on hyrrapp_services)
        List<ServiceSpec> coreSpecs = List.of(
                new ServiceSpec("hyrrapp-core-backend", "hyrrapp-core-backend", 8081)
        );
        startAndWaitSpecs(composeFiles, composeEnv, coreSpecs, "Stage 2: core backend", true);
        waitForHttpHealth("http://127.0.0.1:8081/actuator/health/readiness", HEALTH_WAIT_TIMEOUT);

        // Stage 3: Domain Microservices (isolated DBs + independent Flyway migrations)
        List<ServiceSpec> domainSpecs = List.of(
                new ServiceSpec("hyrrapp-notification-service", "hyrrapp-notification-service", 8082),
                new ServiceSpec("hyrrapp-billing-service", "hyrrapp-billing-service", 8083),
                new ServiceSpec("hyrrapp-search-service", "hyrrapp-search-service", 8088)
        );
        startAndWaitSpecs(composeFiles, composeEnv, domainSpecs, "Stage 3: domain microservices", true);
        waitForHttpHealth("http://127.0.0.1:8082/actuator/health", HEALTH_WAIT_TIMEOUT);
        waitForHttpHealth("http://127.0.0.1:8083/actuator/health", HEALTH_WAIT_TIMEOUT);
        waitForHttpHealth("http://127.0.0.1:8088/actuator/health", HEALTH_WAIT_TIMEOUT);

        // Stage 4: Edge API Gateway & Frontend
        List<ServiceSpec> edgeSpecs = List.of(
                new ServiceSpec("hyrrapp-gateway", "hyrrapp-gateway", 8080),
                new ServiceSpec("hyrrapp-frontend", "hyrrapp-frontend", 3000)
        );
        startAndWaitSpecs(composeFiles, composeEnv, edgeSpecs, "Stage 4: gateway & frontend", true);
        waitForHttpHealth("http://127.0.0.1:8080/actuator/health", HEALTH_WAIT_TIMEOUT);
        waitForHttpHealth("http://127.0.0.1:3000/healthz", HEALTH_WAIT_TIMEOUT);
    }

    private static void startAndWaitSpecs(
            List<Path> composeFiles,
            Map<String, String> composeEnv,
            List<ServiceSpec> specs,
            String label,
            boolean buildIfMissing
    ) {
        List<String> servicesToStart = new ArrayList<>();
        List<ServiceSpec> containersToWait = new ArrayList<>();

        for (ServiceSpec spec : specs) {
            if (isContainerRunning(spec.containerName)) {
                containersToWait.add(spec);
            } else if (isTcpPortReachable("127.0.0.1", spec.hostPort, 400)) {
                log.warn("[DockerLifecycle] Port {} already in use; skipping container {} to avoid port conflict.", spec.hostPort, spec.containerName);
            } else {
                servicesToStart.add(spec.serviceName);
                containersToWait.add(spec);
            }
        }

        if (!servicesToStart.isEmpty()) {
            log.info("[DockerLifecycle] Starting {} via {}: {}", label, composeFiles.get(0).getFileName(), servicesToStart);
            List<String> upArgs = new ArrayList<>(List.of("up", "-d", "--no-deps"));
            if (buildIfMissing) {
                upArgs.add("--build");
            }
            upArgs.addAll(servicesToStart);
            if (!runComposeWithRetry(composeFiles, composeEnv, upArgs)) {
                return;
            }
        } else {
            log.info("[DockerLifecycle] All {} containers are already running.", label);
        }

        for (ServiceSpec spec : containersToWait) {
            waitForContainerHealthy(spec.containerName);
            if (!isTcpPortReachable("127.0.0.1", spec.hostPort, 1000)) {
                log.debug("[DockerLifecycle] Container {} is running; port {} is still warming up.", spec.containerName, spec.hostPort);
            }
        }
    }

    private static void ensureServiceDatabasesAndUsers(Map<String, String> dotEnv) {
        String defaultPass = DotEnvLoader.resolve("DB_PASSWORD", dotEnv, "");
        if (defaultPass.isBlank()) {
            return;
        }
        record DbSpec(String dbName, String roleName, String password) {}
        List<DbSpec> specs = List.of(
                new DbSpec("hyrrapp_notification", "hyrrapp_notification_user",
                        DotEnvLoader.resolve("NOTIFICATION_DB_PASSWORD", dotEnv, defaultPass)),
                new DbSpec("hyrrapp_billing", "hyrrapp_billing_user",
                        DotEnvLoader.resolve("BILLING_DB_PASSWORD", dotEnv, defaultPass)),
                new DbSpec("hyrrapp_search", "hyrrapp_search_user",
                        DotEnvLoader.resolve("SEARCH_DB_PASSWORD", dotEnv, defaultPass))
        );

        for (DbSpec spec : specs) {
            String escapedPass = spec.password.replace("'", "''");
            String roleSql = String.format(
                    "DO $$ BEGIN IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '%s') THEN CREATE ROLE %s WITH LOGIN PASSWORD '%s'; END IF; END $$;",
                    spec.roleName, spec.roleName, escapedPass
            );
            exec(List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", "postgres", "-c", roleSql),
                    null, Duration.ofSeconds(10));

            CommandResult dbCheck = exec(
                    List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", "postgres", "-tAc",
                            "SELECT 1 FROM pg_database WHERE datname = '" + spec.dbName + "';"),
                    null, Duration.ofSeconds(10)
            );
            if (!"1".equals(dbCheck.output.trim())) {
                log.info("[DockerLifecycle] Creating isolated service database {} (owner: {})...", spec.dbName, spec.roleName);
                exec(List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", "postgres", "-c",
                        "CREATE DATABASE " + spec.dbName + " OWNER " + spec.roleName + ";"), null, Duration.ofSeconds(10));
            }
            exec(List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", spec.dbName, "-c",
                    "GRANT ALL PRIVILEGES ON DATABASE " + spec.dbName + " TO " + spec.roleName + "; GRANT ALL ON SCHEMA public TO " + spec.roleName + ";"),
                    null, Duration.ofSeconds(10));
        }

        // Provision least-privilege non-superuser role for hyrrapp-core-backend (enforced by ProductionReferralRlsValidator)
        String corePass = DotEnvLoader.resolve("CORE_DB_PASSWORD", dotEnv, defaultPass).replace("'", "''");
        String coreRoleSql = String.format(
                "DO $$ BEGIN IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_core_user') THEN CREATE ROLE hyrrapp_core_user WITH LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD '%s'; ELSE ALTER ROLE hyrrapp_core_user WITH LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD '%s'; END IF; END $$;",
                corePass, corePass
        );
        exec(List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", "postgres", "-c", coreRoleSql),
                null, Duration.ofSeconds(10));
        exec(List.of("docker", "exec", "hyrrapp-services-postgres", "psql", "-U", "postgres", "-d", "hyrrapp_services", "-c",
                "GRANT CONNECT ON DATABASE hyrrapp_services TO hyrrapp_core_user; "
                        + "GRANT USAGE ON SCHEMA public TO hyrrapp_core_user; "
                        + "GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO hyrrapp_core_user; "
                        + "GRANT USAGE, SELECT, UPDATE ON ALL SEQUENCES IN SCHEMA public TO hyrrapp_core_user; "
                        + "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO hyrrapp_core_user; "
                        + "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT, UPDATE ON SEQUENCES TO hyrrapp_core_user;"),
                null, Duration.ofSeconds(15));
    }

    private static void ensureMicroserviceJarsBuilt(Path workDir) {
        List<Path> requiredJars = List.of(
                workDir.resolve("services/hyrrapp-gateway/target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar"),
                workDir.resolve("services/hyrrapp-notification-service/target/hyrrapp-notification-service-0.0.1-SNAPSHOT.jar"),
                workDir.resolve("services/hyrrapp-billing-service/target/hyrrapp-billing-service-0.0.1-SNAPSHOT.jar"),
                workDir.resolve("services/hyrrapp-search-service/target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar")
        );
        boolean anyMissing = requiredJars.stream().anyMatch(p -> !Files.isRegularFile(p));
        if (!anyMissing) {
            return;
        }
        boolean isWindows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String mvnw = workDir.resolve(isWindows ? "mvnw.cmd" : "mvnw").toString();
        log.info("[DockerLifecycle] Building missing microservice JARs via services/pom.xml...");
        CommandResult res = exec(
                List.of(mvnw, "-f", workDir.resolve("services/pom.xml").toString(),
                        "package", "-DskipTests",
                        "-pl", "hyrrapp-common,hyrrapp-gateway,hyrrapp-notification-service,hyrrapp-billing-service,hyrrapp-search-service",
                        "-am", "-B"),
                null,
                COMPOSE_UP_TIMEOUT
        );
        if (res.exitCode != 0) {
            log.warn("[DockerLifecycle] Microservices Maven package exited with code {}.", res.exitCode);
        }
    }

    private static boolean verifyRedisAuth(String containerName, String expectedPassword) {
        List<String> cmd = new ArrayList<>(List.of("docker", "exec"));
        if (expectedPassword != null && !expectedPassword.isBlank()) {
            cmd.add("-e");
            cmd.add("REDISCLI_AUTH=" + expectedPassword);
        }
        cmd.add(containerName);
        cmd.add("redis-cli");
        cmd.add("ping");

        CommandResult res = exec(cmd, null, Duration.ofSeconds(8));
        return res.exitCode == 0 && res.output.trim().equalsIgnoreCase("PONG");
    }

    private static boolean isContainerRunning(String containerName) {
        CommandResult res = exec(
                List.of("docker", "inspect", "--format", "{{.State.Running}}", containerName),
                null,
                Duration.ofSeconds(5)
        );
        return res.exitCode == 0 && "true".equalsIgnoreCase(res.output.trim());
    }

    private static void waitForContainerHealthy(String containerName) {
        long deadlineNanos = System.nanoTime() + HEALTH_WAIT_TIMEOUT.toNanos();
        boolean loggedWaiting = false;
        while (System.nanoTime() < deadlineNanos) {
            CommandResult res = exec(
                    List.of("docker", "inspect", "--format", "{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}", containerName),
                    null,
                    Duration.ofSeconds(5)
            );
            if (res.exitCode != 0 && res.output.toLowerCase(Locale.ROOT).contains("no such object")) {
                log.warn("[DockerLifecycle] Container {} does not exist; aborting health wait.", containerName);
                return;
            }
            String status = res.output.trim().toLowerCase(Locale.ROOT);
            if ("healthy".equals(status) || "running".equals(status)) {
                log.info("[DockerLifecycle] Container {} is {}.", containerName, status);
                return;
            }
            if (!loggedWaiting) {
                log.info("[DockerLifecycle] Waiting for container {} to become healthy (current: {})...", containerName, status.isEmpty() ? "starting" : status);
                loggedWaiting = true;
            }
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.warn("[DockerLifecycle] Timed out waiting for container {} to report healthy.", containerName);
    }

    private static boolean runComposeWithRetry(List<Path> composeFiles, Map<String, String> dotEnv, List<String> args) {
        for (int attempt = 1; attempt <= COMPOSE_MAX_ATTEMPTS; attempt++) {
            CommandResult res = runCompose(composeFiles, dotEnv, args);
            if (res.exitCode == 0) {
                return true;
            }
            if (attempt < COMPOSE_MAX_ATTEMPTS) {
                log.warn("[DockerLifecycle] docker compose attempt {}/{} failed (exit={}); retrying in 3s...",
                        attempt, COMPOSE_MAX_ATTEMPTS, res.exitCode);
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            } else {
                log.warn("[DockerLifecycle] docker compose command exited with code {}: {}", res.exitCode, res.output.trim());
            }
        }
        return false;
    }

    private static CommandResult runCompose(List<Path> composeFiles, Map<String, String> dotEnv, List<String> args) {
        List<String> cmd = new ArrayList<>(List.of("docker", "compose"));
        for (Path cf : composeFiles) {
            cmd.add("-f");
            cmd.add(cf.toString());
        }
        Path envFile = composeFiles.get(0).getParent().resolve(".env");
        if (Files.isRegularFile(envFile)) {
            cmd.add("--env-file");
            cmd.add(envFile.toString());
        }
        cmd.addAll(args);
        Duration timeout = (!args.isEmpty() && "up".equals(args.get(0))) ? COMPOSE_UP_TIMEOUT : COMMAND_TIMEOUT;
        return exec(cmd, dotEnv, timeout);
    }

    private static void waitForHttpHealth(String url, Duration timeout) {
        java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(url))
                .timeout(Duration.ofSeconds(4))
                .GET()
                .build();
        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadlineNanos) {
            try {
                java.net.http.HttpResponse<String> response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    log.info("[DockerLifecycle] Application health check passed: {} -> HTTP {}", url, response.statusCode());
                    return;
                }
            } catch (Exception ignored) {
                // Service still warming up
            }
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.warn("[DockerLifecycle] Timed out waiting for HTTP health check: {}", url);
    }

    private static void registerShutdownHook(List<Path> composeFiles, Map<String, String> dotEnv) {
        if (shutdownHookRegistered) {
            return;
        }
        shutdownHookRegistered = true;
        boolean stopOnShutdown = "true".equalsIgnoreCase(
                DotEnvLoader.resolve("hyrrapp.docker.stop-on-shutdown", dotEnv, "false")
        );
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (stopOnShutdown) {
                log.info("[DockerLifecycle] Stopping Docker Compose infrastructure on application shutdown...");
                runCompose(composeFiles, dotEnv, List.of("stop"));
            } else {
                log.debug("[DockerLifecycle] Application shutting down; preserving running Docker infrastructure containers and volumes.");
            }
        }, "hyrrapp-docker-shutdown"));
    }

    private static void withProcessLock(Path workDir, Runnable action) {
        Path lockDir = workDir.resolve("target");
        Path lockFile = (Files.isDirectory(lockDir) ? lockDir : Path.of(System.getProperty("java.io.tmpdir")))
                .resolve(".hyrrapp-docker-lifecycle.lock");
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock ignored = channel.lock()) {
            action.run();
        } catch (IOException ex) {
            log.debug("[DockerLifecycle] Could not acquire file lock {}; proceeding with JVM lock.", lockFile);
            action.run();
        }
    }

    static boolean isLocalHost(String host) {
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equalsIgnoreCase(host) || "::1".equalsIgnoreCase(host);
    }

    static int parsePort(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    static boolean isTcpPortReachable(String host, int port, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    private static CommandResult exec(List<String> command, Map<String, String> extraEnv, Duration timeout) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        if (extraEnv != null && !extraEnv.isEmpty()) {
            Map<String, String> env = pb.environment();
            extraEnv.forEach((k, v) -> {
                if (v != null && !v.isEmpty() && !env.containsKey(k)) {
                    env.put(k, v);
                }
            });
        }
        try {
            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append(System.lineSeparator());
                }
            }
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new CommandResult(-1, output.toString());
            }
            return new CommandResult(process.exitValue(), output.toString());
        } catch (IOException ex) {
            return new CommandResult(-1, ex.getMessage() != null ? ex.getMessage() : "");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new CommandResult(-1, "");
        }
    }

    private record ServiceSpec(String serviceName, String containerName, int hostPort) {}

    private record CommandResult(int exitCode, String output) {}
}
