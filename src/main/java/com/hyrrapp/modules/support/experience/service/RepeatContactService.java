package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.CorrectRepeatContactRequest;
import com.hyrrapp.modules.support.experience.dto.RepeatContactDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface RepeatContactService {
    RepeatContactDto detectRepeatContact(String ticketReference);
    RepeatContactDto getRepeatContact(String repeatId);
    Page<RepeatContactDto> searchRepeatContacts(String status, String companyId, String matchingMethod, LocalDateTime start, LocalDateTime end, Pageable pageable);
    RepeatContactDto correctClassification(String repeatId, CorrectRepeatContactRequest request, UserPrincipal principal);
    List<RepeatContactDto> getRepeatHistoryForCustomer(Long customerId);
}

