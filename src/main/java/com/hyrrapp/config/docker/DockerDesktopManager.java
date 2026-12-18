package com.hyrrapp.config.docker;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Ensures the Docker CLI and daemon (Docker Desktop on Windows/macOS) are running
 * before Compose infrastructure is orchestrated.
 */
@Slf4j
public final class DockerDesktopManager {

    private static final Duration DAEMON_READY_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);

    private DockerDesktopManager() {}

    public static boolean isDockerCliAvailable() {
        return runQuietly(List.of("docker", "--version"), Duration.ofSeconds(5)) == 0;
    }

    public static boolean isDockerDaemonReady() {
        return runQuietly(List.of("docker", "info", "--format", "{{.ServerVersion}}"), Duration.ofSeconds(8)) == 0;
    }

    public static boolean ensureDockerDaemonRunning() {
        if (!isDockerCliAvailable()) {
            log.warn("[DockerLifecycle] Docker CLI is not available on PATH; skipping automated container startup.");
            return false;
        }
        if (isDockerDaemonReady()) {
            return true;
        }

        log.info("[DockerLifecycle] Docker daemon is not running. Attempting to start Docker Desktop...");
        if (!launchDockerDesktop()) {
            log.warn("[DockerLifecycle] Could not automatically launch Docker Desktop. Please start Docker manually.");
            return false;
        }

        long deadlineNanos = System.nanoTime() + DAEMON_READY_TIMEOUT.toNanos();
        while (System.nanoTime() < deadlineNanos) {
            if (isDockerDaemonReady()) {
                log.info("[DockerLifecycle] Docker daemon is ready.");
                return true;
            }
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        log.warn("[DockerLifecycle] Timed out after {}s waiting for Docker daemon to become ready.",
                DAEMON_READY_TIMEOUT.toSeconds());
        return false;
    }

    private static boolean launchDockerDesktop() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                Path exe = findWindowsDockerDesktop();
                if (exe == null) {
                    return false;
                }
                new ProcessBuilder(exe.toString())
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
                return true;
            } else if (os.contains("mac")) {
                return runQuietly(List.of("open", "-a", "Docker"), Duration.ofSeconds(10)) == 0;
            } else {
                return runQuietly(List.of("systemctl", "--user", "start", "docker-desktop"), Duration.ofSeconds(10)) == 0
                        || runQuietly(List.of("sudo", "-n", "systemctl", "start", "docker"), Duration.ofSeconds(10)) == 0;
            }
        } catch (IOException ex) {
            log.debug("[DockerLifecycle] Failed to launch Docker Desktop: {}", ex.getMessage());
            return false;
        }
    }

    private static Path findWindowsDockerDesktop() {
        String programFiles = System.getenv("ProgramFiles");
        String localAppData = System.getenv("LOCALAPPDATA");
        List<Path> candidates = new java.util.ArrayList<>(List.of(
                Path.of(programFiles != null ? programFiles : "C:\\Program Files", "Docker", "Docker", "Docker Desktop.exe"),
                Path.of("C:\\Program Files\\Docker\\Docker\\Docker Desktop.exe")
        ));
        if (localAppData != null && !localAppData.isBlank()) {
            candidates.add(Path.of(localAppData, "Programs", "DockerDesktop", "Docker Desktop.exe"));
            candidates.add(Path.of(localAppData, "Programs", "Docker", "Docker", "Docker Desktop.exe"));
            candidates.add(Path.of(localAppData, "Docker", "Docker Desktop.exe"));
        }
        // Fallback: derive from `where docker` (e.g. .../DockerDesktop/resources/bin/docker.exe)
        Path fromWhere = deriveFromDockerCliOnWindows();
        if (fromWhere != null) {
            candidates.add(fromWhere);
        }
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static Path deriveFromDockerCliOnWindows() {
        try {
            Process p = new ProcessBuilder("where", "docker").redirectErrorStream(true).start();
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line = r.readLine();
                if (p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0 && line != null && !line.isBlank()) {
                    Path dockerExe = Path.of(line.trim());
                    Path parent = dockerExe.getParent(); // .../bin
                    if (parent != null && parent.getParent() != null && parent.getParent().getParent() != null) {
                        return parent.getParent().getParent().resolve("Docker Desktop.exe");
                    }
                }
            }
        } catch (Exception ignored) {
            // Best-effort lookup
        }
        return null;
    }

    static int runQuietly(List<String> command, Duration timeout) {
        try {
            Process process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return -1;
            }
            return process.exitValue();
        } catch (IOException ex) {
            return -1;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return -1;
        }
    }
}
