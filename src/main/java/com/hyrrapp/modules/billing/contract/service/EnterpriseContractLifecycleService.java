package com.hyrrapp.modules.billing.contract.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.contract.domain.ContractStatus;
import com.hyrrapp.modules.billing.contract.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EnterpriseContractLifecycleService {

    EnterpriseContractDto createDraft(CreateContractRequest request, User actor);

    EnterpriseContractDto updateDraft(Long contractId, UpdateContractRequest request, User actor);

    EnterpriseContractDto submitForApproval(Long contractId, SubmitContractRequest request, User actor);

    EnterpriseContractDto reviewContract(Long contractId, ReviewContractRequest request, User actor);

    EnterpriseContractDto approveContract(Long contractId, ApproveContractRequest request, User actor);

    EnterpriseContractDto rejectContract(Long contractId, RejectContractRequest request, User actor);

    EnterpriseContractDto publishVersion(Long contractId, Long versionId, User actor);

    EnterpriseContractDto suspendContract(Long contractId, SuspendContractRequest request, User actor);

    EnterpriseContractDto resumeContract(Long contractId, User actor);

    EnterpriseContractDto terminateContract(Long contractId, TerminateContractRequest request, User actor);

    EnterpriseContractDto cancelContract(Long contractId, String reason, User actor);

    ContractVersionDto createAmendmentVersion(Long contractId, CreateContractVersionRequest request, User actor);

    ContractDocumentDto uploadDocument(Long contractId, String docName, String docType, String url, Long sizeBytes, User actor);

    EnterpriseContractDto getContractById(Long contractId, boolean isPlatformAdmin);

    List<EnterpriseContractDto> getContractsByCompany(Long companyId, boolean isPlatformAdmin);

    Page<EnterpriseContractDto> searchContracts(Long companyId, ContractStatus status, String search, Pageable pageable, boolean isPlatformAdmin);

    Page<EnterpriseContractDto> getPendingApprovals(Pageable pageable);

    List<EnterpriseContractDto> getExpiringContracts(int daysAhead);

    List<ContractVersionDto> getVersions(Long contractId);

    ContractVersionDto getVersion(Long contractId, Long versionId);

    List<ContractHistoryDto> getHistory(Long contractId);

    List<ContractDocumentDto> getDocuments(Long contractId);

    ContractDashboardSummaryDto getDashboardSummary();

    void processScheduledActivationsAndExpirations();
}
