package com.hyrrapp.modules.search.export.enums;

public enum ExportFileFormat {
    CSV,
    XLSX,
    PDF;

    public String getContentType() {
        return switch (this) {
            case CSV -> "text/csv; charset=UTF-8";
            case XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
        };
    }

    public String getFileExtension() {
        return switch (this) {
            case CSV -> ".csv";
            case XLSX -> ".xlsx";
            case PDF -> ".pdf";
        };
    }
}

