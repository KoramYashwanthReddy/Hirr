package com.hyrrapp.modules.company.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "hirr")
@Getter
@Setter
public class InvitationProperties {

    private Invitations invitations = new Invitations();
    private RoleActivation roleActivation = new RoleActivation();
    private String appBaseUrl = "http://localhost:8080";

    public int getReminderDays() {
        return invitations != null && invitations.getReminder() != null ? invitations.getReminder().getDaysAfterInvitation() : 3;
    }

    public int getExpiringWarningHours() {
        return invitations != null && invitations.getExpiringSoon() != null ? invitations.getExpiringSoon().getHoursBeforeExpiry() : 24;
    }

    public String getAppBaseUrl() {
        return appBaseUrl != null ? appBaseUrl : "http://localhost:8080";
    }

    @Getter
    @Setter
    public static class Invitations {
        private Reminder reminder = new Reminder();
        private ExpiringSoon expiringSoon = new ExpiringSoon();

        @Getter
        @Setter
        public static class Reminder {
            private boolean enabled = true;
            private int daysAfterInvitation = 3;
        }

        @Getter
        @Setter
        public static class ExpiringSoon {
            private boolean enabled = true;
            private int hoursBeforeExpiry = 24;
        }
    }

    @Getter
    @Setter
    public static class RoleActivation {
        private ResumeReminder resumeReminder = new ResumeReminder();

        public int getIdleResumeHours() {
            return resumeReminder != null ? resumeReminder.getHoursAfterInactivity() : 24;
        }

        @Getter
        @Setter
        public static class ResumeReminder {
            private boolean enabled = true;
            private int hoursAfterInactivity = 24;
        }
    }
}
