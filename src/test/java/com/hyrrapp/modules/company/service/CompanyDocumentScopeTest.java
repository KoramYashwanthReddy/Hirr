package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.entity.CompanyDocument;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyDocumentRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.company.repository.VerificationEventRepository;
import com.hyrrapp.modules.company.service.impl.CompanyDocumentServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CompanyDocumentScopeTest {

    private CompanyDocumentRepository documentRepository;
    private CompanyAccessPolicyService accessPolicy;
    private CompanyDocumentServiceImpl service;

    @BeforeEach
    void setUp() {
        documentRepository = mock(CompanyDocumentRepository.class);
        accessPolicy = mock(CompanyAccessPolicyService.class);
        service = new CompanyDocumentServiceImpl(documentRepository,
                mock(CompanyVerificationRepository.class), mock(CompanyRepository.class),
                mock(VerificationEventRepository.class), accessPolicy);
    }

    @Test
    void documentLookupIsScopedToAuthorizedCompany() {
        CompanyDocument doc = CompanyDocument.builder().id(7L).build();
        when(documentRepository.findByIdAndCompany_Id(7L, 11L)).thenReturn(Optional.of(doc));

        assertSame(doc, service.getDocumentById(11L, 7L));
        verify(accessPolicy).enforceCompanyMembership(11L, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        verify(documentRepository).findByIdAndCompany_Id(7L, 11L);
        verify(documentRepository, never()).findById(anyLong());
    }

    @Test
    void documentFromDifferentCompanyIsNotFound() {
        when(documentRepository.findByIdAndCompany_Id(7L, 11L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getDocumentById(11L, 7L));
        verify(documentRepository, never()).findById(anyLong());
    }
}
