package com.hyrrapp.modules.communications.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.communications.dto.CommunicationsStatsResponse;
import com.hyrrapp.modules.communications.dto.SendAnnouncementRequest;
import com.hyrrapp.modules.communications.dto.SendMessageRequest;
import com.hyrrapp.modules.communications.dto.UpdateNotificationSettingsRequest;
import com.hyrrapp.modules.communications.entity.CommunicationMessage;
import com.hyrrapp.modules.communications.entity.NotificationSettings;
import com.hyrrapp.modules.communications.entity.SystemAnnouncement;
import com.hyrrapp.modules.communications.repository.CommunicationMessageRepository;
import com.hyrrapp.modules.communications.repository.NotificationSettingsRepository;
import com.hyrrapp.modules.communications.repository.SystemAnnouncementRepository;
import com.hyrrapp.modules.communications.service.AdminCommunicationsService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminCommunicationsServiceImpl implements AdminCommunicationsService {

    private final CommunicationMessageRepository messageRepository;
    private final SystemAnnouncementRepository announcementRepository;
    private final NotificationSettingsRepository settingsRepository;

    @PostConstruct
    public void seedInitialData() {
        if (messageRepository.count() == 0) {
            messageRepository.save(CommunicationMessage.builder()
                    .sender("System")
                    .avatar("SS")
                    .avatarBg("blue")
                    .title("Welcome to Hyrr Platform!")
                    .snippet("Your account has been successfully created. Here are...")
                    .type("announcement")
                    .typeLabel("Announcement")
                    .typeClass("purple")
                    .priority("Normal")
                    .time("2 hours ago")
                    .dateMeta("2 hours ago • Sep 16, 2024, 09:30 AM")
                    .senderMeta("From: System <noreply@hyrr.com>")
                    .bodyHtml("<p class=\"co-msg-para\">Hi Koram,</p><p class=\"co-msg-para\">Welcome to Hyrr! 🎉<br>Your administrator account has been successfully created.</p>")
                    .status("Unread")
                    .unread(true)
                    .email("noreply@hyrr.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("John Peterson")
                    .avatar("JP")
                    .avatarBg("green")
                    .title("Interview Schedule Updated")
                    .snippet("Your interview for Frontend Developer has been resch...")
                    .type("notification")
                    .typeLabel("Notification")
                    .typeClass("blue")
                    .priority("Normal")
                    .time("5 hours ago")
                    .dateMeta("5 hours ago • Sep 16, 2024, 06:15 AM")
                    .senderMeta("From: John Peterson <john.p@company.com>")
                    .bodyHtml("<p class=\"co-msg-para\">Hi Koram,</p><p class=\"co-msg-para\">The technical interview for Frontend Developer position with candidate Sarah Jenkins has been rescheduled to <strong>Tomorrow, 3:00 PM EST</strong>.</p>")
                    .status("Read")
                    .unread(false)
                    .email("john.p@company.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("ACME Corp")
                    .avatar("AC")
                    .avatarBg("purple")
                    .title("Application Status Update")
                    .snippet("Your application for Software Engineer is under review.")
                    .type("update")
                    .typeLabel("Update")
                    .typeClass("green")
                    .priority("Normal")
                    .time("1 day ago")
                    .dateMeta("1 day ago • Sep 15, 2024, 02:45 PM")
                    .senderMeta("From: ACME HR <recruiting@acmecorp.com>")
                    .bodyHtml("<p class=\"co-msg-para\">Hello Team,</p><p class=\"co-msg-para\">Application status for <strong>Senior Software Engineer (Job ID #402)</strong> has been moved to <strong>Technical Evaluation Stage</strong>.</p>")
                    .status("Read")
                    .unread(false)
                    .email("recruiting@acmecorp.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("Riya Kapoor")
                    .avatar("RK")
                    .avatarBg("pink")
                    .title("New Feature Available")
                    .snippet("We're excited to announce the AI Interview Assistant...")
                    .type("announcement")
                    .typeLabel("Announcement")
                    .typeClass("purple")
                    .priority("Normal")
                    .time("2 days ago")
                    .dateMeta("2 days ago • Sep 14, 2024, 11:20 AM")
                    .senderMeta("From: Riya Kapoor <riya.k@hyrr.io>")
                    .bodyHtml("<p class=\"co-msg-para\">Hi Everyone 👋</p><p class=\"co-msg-para\">We are thrilled to launch the <strong>AI Interview Assistant 2.0</strong>! This update includes real-time audio transcription and automated scoring.</p>")
                    .status("Unread")
                    .unread(true)
                    .email("riya.k@hyrr.io")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("TechNova Solutions")
                    .avatar("TS")
                    .avatarBg("teal")
                    .title("Feedback Request")
                    .snippet("We'd love to hear your feedback about your recent int...")
                    .type("request")
                    .typeLabel("Request")
                    .typeClass("orange")
                    .priority("Normal")
                    .time("3 days ago")
                    .dateMeta("3 days ago • Sep 13, 2024, 04:00 PM")
                    .senderMeta("From: TechNova HR <feedback@technova.com>")
                    .bodyHtml("<p class=\"co-msg-para\">Dear Koram,</p><p class=\"co-msg-para\">Thank you for completing the interview rounds with TechNova Solutions. We would greatly appreciate your feedback on the process.</p>")
                    .status("Read")
                    .unread(false)
                    .email("feedback@technova.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("System")
                    .avatar("SV")
                    .avatarBg("red")
                    .title("Security Alert: New Device Login")
                    .snippet("New login detected from a new device.")
                    .type("security")
                    .typeLabel("Security")
                    .typeClass("red")
                    .priority("High")
                    .time("4 days ago")
                    .dateMeta("4 days ago • Sep 12, 2024, 08:14 PM")
                    .senderMeta("From: Security Center <security@hyrr.com>")
                    .bodyHtml("<p class=\"co-msg-para\">SECURITY NOTICE 🚨</p><p class=\"co-msg-para\">A new login to your administrator account was recorded from IP <strong>192.168.1.104 (Bengaluru, IN)</strong> using Chrome 128 on Windows 11.</p>")
                    .status("Unread")
                    .unread(true)
                    .email("security@hyrr.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("Neha Das")
                    .avatar("ND")
                    .avatarBg("cyan")
                    .title("Interview Reminder")
                    .snippet("Your interview is scheduled tomorrow at 10:00 AM.")
                    .type("reminder")
                    .typeLabel("Reminder")
                    .typeClass("cyan")
                    .priority("Normal")
                    .time("4 days ago")
                    .dateMeta("4 days ago • Sep 12, 2024, 02:00 PM")
                    .senderMeta("From: Neha Das <neha.das@company.org>")
                    .bodyHtml("<p class=\"co-msg-para\">Hi Koram,</p><p class=\"co-msg-para\">This is a reminder for your upcoming System Architecture Interview tomorrow at 10:00 AM IST.</p>")
                    .status("Read")
                    .unread(false)
                    .email("neha.das@company.org")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("PeopleFirst")
                    .avatar("PP")
                    .avatarBg("green")
                    .title("Welcome to PeopleFirst")
                    .snippet("Get started with your account setup and profile comp...")
                    .type("announcement")
                    .typeLabel("Announcement")
                    .typeClass("purple")
                    .priority("Normal")
                    .time("5 days ago")
                    .dateMeta("5 days ago • Sep 11, 2024, 10:00 AM")
                    .senderMeta("From: PeopleFirst <welcome@peoplefirst.com>")
                    .bodyHtml("<p class=\"co-msg-para\">Welcome to PeopleFirst Enterprise Network!</p><p class=\"co-msg-para\">Your organization has successfully integrated with the PeopleFirst HR ecosystem.</p>")
                    .status("Read")
                    .unread(false)
                    .email("welcome@peoplefirst.com")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("Amit Mehta")
                    .avatar("AM")
                    .avatarBg("orange")
                    .title("Document Verification Success")
                    .snippet("Your documents have been successfully verified.")
                    .type("update")
                    .typeLabel("Update")
                    .typeClass("green")
                    .priority("Normal")
                    .time("6 days ago")
                    .dateMeta("6 days ago • Sep 10, 2024, 05:30 PM")
                    .senderMeta("From: Amit Mehta <amit.m@hyrr.io>")
                    .bodyHtml("<p class=\"co-msg-para\">Hi Koram,</p><p class=\"co-msg-para\">All compliance and corporate identity verification documents for TechNova Solutions have been approved.</p>")
                    .status("Read")
                    .unread(false)
                    .email("amit.m@hyrr.io")
                    .build());

            messageRepository.save(CommunicationMessage.builder()
                    .sender("Hyrr Labs")
                    .avatar("HL")
                    .avatarBg("indigo")
                    .title("Platform Maintenance Window")
                    .snippet("Scheduled maintenance on Sept 20, 2024 from 2 AM...")
                    .type("announcement")
                    .typeLabel("Announcement")
                    .typeClass("purple")
                    .priority("Normal")
                    .time("1 week ago")
                    .dateMeta("1 week ago • Sep 09, 2024, 12:00 PM")
                    .senderMeta("From: Hyrr Ops <ops@hyrr.com>")
                    .bodyHtml("<p class=\"co-msg-para\">System Maintenance Schedule 🛠️</p><p class=\"co-msg-para\">Hyrr servers will undergo routine database optimization on Sept 20, 2024 between 02:00 AM and 04:00 AM UTC.</p>")
                    .status("Read")
                    .unread(false)
                    .email("ops@hyrr.com")
                    .build());
        }

        if (settingsRepository.count() == 0) {
            settingsRepository.save(NotificationSettings.builder()
                    .newApplicationAlerts(true)
                    .interviewScheduleAlerts(true)
                    .scorecardReminders(true)
                    .securityAnomalyAlerts(true)
                    .digestFrequency("Daily Digest (9:00 AM)")
                    .senderAddress("Hyrr Platform <noreply@hyrr.com>")
                    .build());
        }
    }

    @Override
    public CommunicationsStatsResponse getCommunicationsStats() {
        long total = messageRepository.count();
        long unread = messageRepository.countByUnread(true);
        long announcements = messageRepository.countByTypeIgnoreCase("announcement");
        long activeRecipients = Math.max(1248, total * 85);

        return CommunicationsStatsResponse.builder()
                .totalMessages(total)
                .unreadMessages(unread)
                .announcements(announcements)
                .activeRecipients(activeRecipients)
                .build();
    }

    @Override
    public List<CommunicationMessage> getMessages(String filter, String status, String query) {
        String f = filter != null ? filter : "all";
        String st = status != null ? status : "all";
        String q = query != null ? query.trim() : "";

        return messageRepository.searchMessages(f, st, q);
    }

    @Override
    public CommunicationMessage getMessageDetail(Long id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Message", "id", id));
    }

    @Override
    public CommunicationMessage sendMessage(SendMessageRequest request) {
        String category = request.getCategory() != null ? request.getCategory() : "Notification";
        String type = category.toLowerCase().contains("announcement") ? "announcement" :
                category.toLowerCase().contains("update") ? "update" :
                category.toLowerCase().contains("request") ? "request" :
                category.toLowerCase().contains("security") ? "security" : "notification";
        String typeClass = type.equals("announcement") ? "purple" :
                type.equals("update") ? "green" :
                type.equals("request") ? "orange" :
                type.equals("security") ? "red" : "blue";

        String sender = request.getRecipient() != null && !request.getRecipient().isBlank() ? request.getRecipient() : "System";
        String avatar = sender.length() >= 2 ? sender.substring(0, 2).toUpperCase() : "CM";

        CommunicationMessage msg = CommunicationMessage.builder()
                .sender(sender)
                .avatar(avatar)
                .avatarBg("blue")
                .title(request.getSubject())
                .snippet(request.getBody() != null && request.getBody().length() > 60 ? request.getBody().substring(0, 60) + "..." : request.getBody())
                .bodyHtml("<p class=\"co-msg-para\">" + (request.getBody() != null ? request.getBody().replace("\n", "<br>") : "") + "</p>")
                .type(type)
                .typeLabel(category)
                .typeClass(typeClass)
                .priority(request.getPriority() != null ? request.getPriority() : "Normal")
                .attachmentName(request.getAttachment())
                .time("Just now")
                .dateMeta("Just now • " + LocalDateTime.now())
                .senderMeta("To: " + sender)
                .status("Unread")
                .unread(true)
                .email(sender.contains("@") ? sender : "recipient@hyrr.com")
                .build();

        return messageRepository.save(msg);
    }

    @Override
    public SystemAnnouncement sendAnnouncement(SendAnnouncementRequest request) {
        SystemAnnouncement announcement = SystemAnnouncement.builder()
                .audience(request.getAudience() != null ? request.getAudience() : "All Platform Users")
                .type(request.getType() != null ? request.getType() : "Platform Announcement")
                .title(request.getTitle())
                .body(request.getBody())
                .bannerChannel(request.getBannerChannel() != null ? request.getBannerChannel() : true)
                .emailChannel(request.getEmailChannel() != null ? request.getEmailChannel() : true)
                .pushChannel(request.getPushChannel() != null ? request.getPushChannel() : false)
                .build();

        SystemAnnouncement saved = announcementRepository.save(announcement);

        messageRepository.save(CommunicationMessage.builder()
                .sender("System (" + saved.getAudience() + ")")
                .avatar("SA")
                .avatarBg("purple")
                .title(saved.getTitle())
                .snippet(saved.getBody() != null && saved.getBody().length() > 60 ? saved.getBody().substring(0, 60) + "..." : saved.getBody())
                .bodyHtml("<p class=\"co-msg-para\">" + (saved.getBody() != null ? saved.getBody().replace("\n", "<br>") : "") + "</p>")
                .type("announcement")
                .typeLabel("Announcement")
                .typeClass("purple")
                .priority("Normal")
                .time("Just now")
                .dateMeta("Just now • " + LocalDateTime.now())
                .senderMeta("From: System Announcement Engine")
                .status("Unread")
                .unread(true)
                .email("announcements@hyrr.com")
                .build());

        return saved;
    }

    @Override
    public CommunicationMessage toggleReadStatus(Long id, Boolean unread) {
        CommunicationMessage msg = getMessageDetail(id);
        boolean targetUnread = unread != null ? unread : !Boolean.TRUE.equals(msg.getUnread());
        msg.setUnread(targetUnread);
        msg.setStatus(targetUnread ? "Unread" : "Read");
        return messageRepository.save(msg);
    }

    @Override
    public void deleteMessage(Long id) {
        if (!messageRepository.existsById(id)) {
            throw new ResourceNotFoundException("Message", "id", id);
        }
        messageRepository.deleteById(id);
    }

    @Override
    @Transactional
    public void bulkReadMessages(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        List<CommunicationMessage> messages = messageRepository.findAllByIdIn(ids);
        for (CommunicationMessage msg : messages) {
            msg.setUnread(false);
            msg.setStatus("Read");
        }
        messageRepository.saveAll(messages);
    }

    @Override
    @Transactional
    public void bulkDeleteMessages(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        messageRepository.deleteAllById(ids);
    }

    @Override
    public NotificationSettings getSettings() {
        return settingsRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> settingsRepository.save(NotificationSettings.builder()
                        .newApplicationAlerts(true)
                        .interviewScheduleAlerts(true)
                        .scorecardReminders(true)
                        .securityAnomalyAlerts(true)
                        .digestFrequency("Daily Digest (9:00 AM)")
                        .senderAddress("Hyrr Platform <noreply@hyrr.com>")
                        .build()));
    }

    @Override
    public NotificationSettings updateSettings(UpdateNotificationSettingsRequest request) {
        NotificationSettings settings = getSettings();
        if (request.getNewApplicationAlerts() != null) settings.setNewApplicationAlerts(request.getNewApplicationAlerts());
        if (request.getInterviewScheduleAlerts() != null) settings.setInterviewScheduleAlerts(request.getInterviewScheduleAlerts());
        if (request.getScorecardReminders() != null) settings.setScorecardReminders(request.getScorecardReminders());
        if (request.getSecurityAnomalyAlerts() != null) settings.setSecurityAnomalyAlerts(request.getSecurityAnomalyAlerts());
        if (request.getDigestFrequency() != null) settings.setDigestFrequency(request.getDigestFrequency());
        if (request.getSenderAddress() != null) settings.setSenderAddress(request.getSenderAddress());

        return settingsRepository.save(settings);
    }
}
