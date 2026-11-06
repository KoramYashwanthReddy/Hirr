package com.hyrrapp.modules.resumeintelligence.versioning.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeReplacementResponseDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionAuditDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType;
import com.hyrrapp.modules.user.entity.UserDocument;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

public interface ResumeVersionService {

    ResumeVersion createInitialVersion(User candidate, UserDocument document, String fileChecksum, String description);

    ResumeVersion createNextVersion(User candidate, Long parentDocumentId, UserDocument newDoc, String fileChecksum, String description, ProvenanceType provenanceType);

    ResumeVersion getOrCreateVersionForDocument(User candidate, UserDocument doc);

    List<ResumeVersionDto> listVersionsForResume(UserPrincipal principal, Long resumeId);

    ResumeVersionDto getVersionByNumber(UserPrincipal principal, Long resumeId, Integer versionNumber);

    ResumeVersionDto getCurrentVersion(UserPrincipal principal, Long resumeId);

    ResumeReplacementResponseDto replaceResume(UserPrincipal principal, Long resumeId, MultipartFile file, String description);

    void recordDuplicateUpload(User candidate, Long rootDocumentId, String checksum);

    void associateExtractionResult(User candidate, Long documentId, ExtractionResult extractionResult);

    ResumeExtractionResultEntity getExtractionForVersion(UserPrincipal principal, Long resumeId, Integer versionNumber);

    ResumeParsingResultDto getParsingResultForVersion(UserPrincipal principal, Long resumeId, Integer versionNumber);

    ResumeParsingResultDto associateParsingResult(User candidate, Long resumeId, Integer versionNumber,
                                                  String parserVersion, String schemaVersion, ParsingStatus status,
                                                  String structuredPayload, List<String> sections,
                                                  BigDecimal confidence, String failureReason);

    List<ResumeVersionAuditDto> getVersionAudits(UserPrincipal principal, Long resumeId);
}

