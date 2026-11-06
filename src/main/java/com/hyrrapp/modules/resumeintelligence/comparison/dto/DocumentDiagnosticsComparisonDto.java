package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentDiagnosticsComparisonDto {

    private String baselineFilename;
    private String comparisonFilename;
    private boolean filenameChanged;

    private Long baselineFileSize;
    private Long comparisonFileSize;
    private Long fileSizeDelta;

    private String baselineChecksum;
    private String comparisonChecksum;
    private boolean checksumMatches;

    private Integer baselinePageCount;
    private Integer comparisonPageCount;
    private Integer pageCountDelta;

    private Integer baselineWordCount;
    private Integer comparisonWordCount;
    private Integer wordCountDelta;

    private Integer baselineLineCount;
    private Integer comparisonLineCount;
    private Integer lineCountDelta;

    private Long baselineDurationMs;
    private Long comparisonDurationMs;

    private boolean isContentIdentical;
    private ChangeCategory overallDocumentChangeCategory;
    private String diagnosticsSummary;
}

