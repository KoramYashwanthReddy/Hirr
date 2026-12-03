package com.hyrrapp.modules.support.foundation.service;

import com.hyrrapp.modules.support.foundation.dto.IamFoundationDtos;

import java.util.List;

public interface IamFoundationService {

    IamFoundationDtos.FoundationSummary getSummary();

    List<IamFoundationDtos.ServiceObservation> getTopology();

    List<IamFoundationDtos.AuthorityObservation> getAuthorities();

    List<IamFoundationDtos.Evidence> getEvidence();

    IamFoundationDtos.FoundationSummary verify(String verifiedBy, IamFoundationDtos.VerificationRequest request);
}
