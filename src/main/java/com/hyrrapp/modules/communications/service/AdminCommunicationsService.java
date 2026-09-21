package com.hyrrapp.modules.communications.service;

import com.hyrrapp.modules.communications.dto.CommunicationsStatsResponse;
import com.hyrrapp.modules.communications.dto.SendAnnouncementRequest;
import com.hyrrapp.modules.communications.dto.SendMessageRequest;
import com.hyrrapp.modules.communications.dto.UpdateNotificationSettingsRequest;
import com.hyrrapp.modules.communications.entity.CommunicationMessage;
import com.hyrrapp.modules.communications.entity.NotificationSettings;
import com.hyrrapp.modules.communications.entity.SystemAnnouncement;

import java.util.List;

public interface AdminCommunicationsService {
    CommunicationsStatsResponse getCommunicationsStats();
    List<CommunicationMessage> getMessages(String filter, String status, String query);
    CommunicationMessage getMessageDetail(Long id);
    CommunicationMessage sendMessage(SendMessageRequest request);
    SystemAnnouncement sendAnnouncement(SendAnnouncementRequest request);
    CommunicationMessage toggleReadStatus(Long id, Boolean unread);
    void deleteMessage(Long id);
    void bulkReadMessages(List<Long> ids);
    void bulkDeleteMessages(List<Long> ids);
    NotificationSettings getSettings();
    NotificationSettings updateSettings(UpdateNotificationSettingsRequest request);
}
