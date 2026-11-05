package com.hyrrapp.modules.search.export.service;

public interface SearchExportStorageService {

    String storeReportFile(String reportId, String extension, byte[] content);

    byte[] retrieveReportFile(String storagePath);

    boolean exists(String storagePath);

    void deleteReportFile(String storagePath);

    boolean verifyIntegrity(String storagePath, String expectedSha256);
}

