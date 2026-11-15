package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.*;

import java.util.List;

public interface QualityFormService {

    List<QualityFormDto> listForms();

    QualityFormDto getForm(String formId);

    QualityFormDto createForm(CreateQualityFormRequest request, UserPrincipal principal);

    QualityFormDto updateForm(String formId, UpdateQualityFormRequest request, UserPrincipal principal);

    QualityFormDto publishForm(String formId, UserPrincipal principal);

    QualityFormDto retireForm(String formId, UserPrincipal principal);

    List<QualityFormVersionDto> getFormVersions(String formId);

    QualityFormVersionDto getFormVersion(String formId, Integer versionNumber);
}

