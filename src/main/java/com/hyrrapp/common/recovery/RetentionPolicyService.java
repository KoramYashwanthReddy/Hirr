package com.hyrrapp.common.recovery;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class RetentionPolicyService {

    private final RestoreGuardrails restoreGuardrails;

    @Data
    @Builder
    public static class RetentionReport {
        private int totalFound;
        private int retainedCount;
        private int prunedCount;
        private boolean dryRun;
        private List<String> prunedBackupIds;
    }

    /**
     * Applies retention policy to a backup directory, safely pruning older backups beyond the retention limit.
     *
     * @param backupRootDir Root directory containing backup subdirectories (e.g. backup-1700000000)
     * @param maxDailyRetained Maximum number of daily backups to preserve (e.g. 7)
     * @param dryRun If true, only calculates what would be pruned without deleting files
     */
    public RetentionReport applyRetention(Path backupRootDir, int maxDailyRetained, boolean dryRun) throws IOException {
        restoreGuardrails.validateDestinationPath(backupRootDir);

        if (!Files.exists(backupRootDir) || !Files.isDirectory(backupRootDir)) {
            throw new IllegalArgumentException("Backup root directory must exist: " + backupRootDir);
        }

        if (maxDailyRetained < 1) {
            throw new IllegalArgumentException("maxDailyRetained must be at least 1");
        }

        // List subdirectories matching backup convention
        List<Path> backupDirs;
        try (Stream<Path> stream = Files.list(backupRootDir)) {
            backupDirs = stream
                    .filter(Files::isDirectory)
                    .filter(p -> p.getFileName().toString().startsWith("backup-"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed()) // newest first
                    .collect(Collectors.toList());
        }

        int totalFound = backupDirs.size();
        if (totalFound <= maxDailyRetained) {
            log.info("Retention evaluation: total backups ({}) <= max retained ({}). No pruning needed.",
                    totalFound, maxDailyRetained);
            return RetentionReport.builder()
                    .totalFound(totalFound)
                    .retainedCount(totalFound)
                    .prunedCount(0)
                    .dryRun(dryRun)
                    .prunedBackupIds(List.of())
                    .build();
        }

        List<Path> toPrune = backupDirs.subList(maxDailyRetained, totalFound);
        List<String> prunedNames = toPrune.stream()
                .map(p -> p.getFileName().toString())
                .collect(Collectors.toList());

        for (Path path : toPrune) {
            if (!dryRun) {
                log.info("Pruning expired backup: {}", path);
                deleteDirectoryRecursively(path);
            } else {
                log.info("[DRY RUN] Would prune expired backup: {}", path);
            }
        }

        return RetentionReport.builder()
                .totalFound(totalFound)
                .retainedCount(maxDailyRetained)
                .prunedCount(toPrune.size())
                .dryRun(dryRun)
                .prunedBackupIds(prunedNames)
                .build();
    }

    private void deleteDirectoryRecursively(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException e) {
                            log.warn("Failed deleting file during retention prune: {}", p, e);
                        }
                    });
        }
    }
}
