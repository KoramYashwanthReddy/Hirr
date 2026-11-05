package com.hyrrapp.modules.search.export.service;

import com.hyrrapp.modules.search.export.enums.ExportFileFormat;

import java.util.List;
import java.util.Map;

public interface SearchExportDocumentGenerator {

    byte[] generateDocument(
            ExportFileFormat format,
            String reportTitle,
            String searchQuery,
            String domain,
            Map<String, String> criteriaSummary,
            List<String> headers,
            List<List<Object>> rows
    );
}

