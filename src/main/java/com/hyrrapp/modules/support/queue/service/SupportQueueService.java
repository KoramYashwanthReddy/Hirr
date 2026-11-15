package com.hyrrapp.modules.support.queue.service;

import com.hyrrapp.modules.support.queue.dto.AddQueueMemberRequest;
import com.hyrrapp.modules.support.queue.dto.CreateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.dto.UpdateSupportQueueRequest;

import java.util.List;
import java.util.Optional;

public interface SupportQueueService {

    List<SupportQueueDto> getAllQueues(String companyId, Boolean enabledOnly);

    Optional<SupportQueueDto> getQueueById(String queueId);

    SupportQueueDto getDefaultQueue();

    SupportQueueDto createQueue(CreateSupportQueueRequest request, Long actorUserId);

    SupportQueueDto updateQueue(String queueId, UpdateSupportQueueRequest request, Long actorUserId);

    void deleteOrDisableQueue(String queueId, Long actorUserId);

    List<QueueMembershipDto> getQueueMembers(String queueId);

    QueueMembershipDto addQueueMember(String queueId, AddQueueMemberRequest request, Long actorUserId);

    void removeQueueMember(String queueId, Long userId, Long actorUserId);

    boolean isUserMemberOfQueue(String queueId, Long userId);

    List<SupportQueueDto> getQueuesForUser(Long userId);

    void recordTicketCountDelta(String queueId, int delta);
}

