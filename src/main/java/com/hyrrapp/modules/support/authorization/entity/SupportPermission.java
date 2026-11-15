package com.hyrrapp.modules.support.authorization.entity;

import lombok.Getter;

import java.util.*;

/**
 * Canonical Enterprise Support Permission Catalog.
 * Fully aligned with SRUI-05 Table 4.1 and Module 17 baseline.
 * Naming convention strictly follows: support.<domain>.<action>
 */
@Getter
public enum SupportPermission {

    // --- DASHBOARD ---
    DASHBOARD_READ(
            "support.dashboard.read",
            "DASHBOARD",
            "READ",
            "View Support Dashboard",
            "Access operational metrics, ticket throughput, and support overview widgets.",
            "LOW",
            false,
            List.of("GLOBAL", "COMPANY")
    ),

    // --- TICKET LIFECYCLE ---
    TICKET_READ(
            "support.ticket.read",
            "TICKET",
            "READ",
            "View Support Tickets",
            "Inspect ticket details, history, metadata, and status within assigned scope.",
            "STANDARD",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    TICKET_CREATE(
            "support.ticket.create",
            "TICKET",
            "CREATE",
            "Create Support Ticket",
            "Initiate intake tickets on behalf of users or internal teams.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY")
    ),
    TICKET_UPDATE(
            "support.ticket.update",
            "TICKET",
            "UPDATE",
            "Update Ticket Details",
            "Modify priority, status, categorization, and metadata of tickets.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    TICKET_CLOSE(
            "support.ticket.close",
            "TICKET",
            "CLOSE",
            "Resolve & Close Ticket",
            "Mark ticket as successfully resolved and close lifecycle workflow.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY")
    ),
    TICKET_ESCALATE(
            "support.ticket.escalate",
            "TICKET",
            "ESCALATE",
            "Escalate Support Ticket",
            "Trigger emergency SLA escalation or transfer to tier 2/3 engineering.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    TICKET_REOPEN(
            "support.ticket.reopen",
            "TICKET",
            "REOPEN",
            "Reopen Support Ticket",
            "Reopen ticket within cooldown window.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    TICKET_SELF_ASSIGN(
            "support.ticket.self_assign",
            "TICKET",
            "CLAIM",
            "Claim Support Ticket",
            "Claim unassigned ticket from own queue.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    TICKET_ASSIGN(
            "support.ticket.assign",
            "TICKET",
            "ASSIGN",
            "Assign Support Tickets",
            "Allocate tickets to specific support agents or routing queues.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),

    // --- QUEUE MANAGEMENT ---
    QUEUE_READ(
            "support.queue.read",
            "QUEUE",
            "READ",
            "View Support Queues",
            "View queues, inbox pills, and queue metrics.",
            "LOW",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    QUEUE_MANAGE(
            "support.queue.manage",
            "QUEUE",
            "MANAGE",
            "Manage Support Queues",
            "Create queues, routing priority rules, and assignments.",
            "HIGH",
            true,
            List.of("GLOBAL")
    ),

    // --- AGENT WORKLOAD & CAPACITY ---
    WORKLOAD_READ(
            "support.workload.read",
            "WORKLOAD",
            "READ",
            "View Team Workload",
            "View agent capacity, active tickets, and team distribution.",
            "STANDARD",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    WORKLOAD_MANAGE(
            "support.workload.manage",
            "WORKLOAD",
            "MANAGE",
            "Manage Team Workload",
            "Update capacity limits, force availability status overrides.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    WORKLOAD_SELF(
            "support.workload.self",
            "WORKLOAD",
            "SELF",
            "Manage Personal Availability",
            "Toggle personal availability status and working state.",
            "LOW",
            false,
            List.of("GLOBAL")
    ),

    // --- CONVERSATION & COMMUNICATIONS ---
    CONVERSATION_READ(
            "support.conversation.read",
            "CONVERSATION",
            "READ",
            "Read Customer Conversations",
            "Inspect user messages, public thread comments, and inquiry text.",
            "STANDARD",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    CONVERSATION_REPLY(
            "support.conversation.reply",
            "CONVERSATION",
            "REPLY",
            "Reply to Customer Inquiry",
            "Post outbound official communications to candidates or hiring teams.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),

    // --- INTERNAL NOTES ---
    INTERNAL_NOTE_READ(
            "support.internal_note.read",
            "NOTE",
            "READ",
            "Read Internal Team Notes",
            "Inspect private internal support staff collaboration notes.",
            "STANDARD",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    INTERNAL_NOTE_CREATE(
            "support.internal_note.create",
            "NOTE",
            "CREATE",
            "Post Internal Team Note",
            "Append private operational notes visible only to internal staff.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),

    // --- ATTACHMENTS & SCANNING ---
    ATTACHMENT_READ(
            "support.attachment.read",
            "ATTACHMENT",
            "READ",
            "Download Attachments",
            "View diagnostic files, screenshots, and logs uploaded to support cases.",
            "STANDARD",
            false,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    ATTACHMENT_UPLOAD(
            "support.attachment.upload",
            "ATTACHMENT",
            "UPLOAD",
            "Upload Attachments",
            "Attach diagnostic logs, test artifacts, or documents to ticket context.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    ATTACHMENT_RESCAN(
            "support.attachment.rescan",
            "ATTACHMENT",
            "RESCAN",
            "Rescan Attachments",
            "Trigger on-demand malware and sensitive PAN scanning.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY")
    ),

    // --- EVIDENCE & RETENTION ---
    EVIDENCE_READ(
            "support.evidence.read",
            "EVIDENCE",
            "READ",
            "Verify Evidence & Hashes",
            "Verify SHA-256 hash and immutable evidence audit log.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY", "TEAM")
    ),
    RETENTION_MANAGE(
            "support.retention.manage",
            "RETENTION",
            "MANAGE",
            "Manage Legal Retention Holds",
            "Apply or release legal retention holds on support cases.",
            "CRITICAL",
            true,
            List.of("GLOBAL")
    ),

    // --- CANNED REPLIES & TEMPLATES ---
    REPLY_MANAGE(
            "support.reply.manage",
            "REPLY",
            "MANAGE",
            "Manage Saved Replies",
            "Create, edit, publish, and favorite saved reply templates.",
            "STANDARD",
            true,
            List.of("GLOBAL", "COMPANY")
    ),

    // --- IDENTITY LIFECYCLE ---
    IDENTITY_READ(
            "support.identity.read",
            "IDENTITY",
            "READ",
            "Inspect Support Role Grants",
            "View active and historical support role assignments across staff.",
            "HIGH",
            false,
            List.of("GLOBAL", "COMPANY")
    ),
    IDENTITY_MANAGE(
            "support.identity.manage",
            "IDENTITY",
            "MANAGE",
            "Manage Support Role Grants",
            "Grant, suspend, reinstate, and revoke support roles for users.",
            "CRITICAL",
            true,
            List.of("GLOBAL")
    ),

    // --- AUTHORIZATION & POLICIES ---
    AUTHORIZATION_READ(
            "support.authorization.read",
            "AUTHORIZATION",
            "READ",
            "Inspect Authorization Policies",
            "View role-to-permission matrix, scopes, and active access rules.",
            "HIGH",
            false,
            List.of("GLOBAL")
    ),
    AUTHORIZATION_MANAGE(
            "support.authorization.manage",
            "AUTHORIZATION",
            "MANAGE",
            "Manage Authorization Policies",
            "Update permission mappings, simulate policies, and enforce constraints.",
            "CRITICAL",
            true,
            List.of("GLOBAL")
    ),

    // --- AUDIT TRAIL ---
    AUDIT_READ(
            "support.audit.read",
            "AUDIT",
            "READ",
            "Inspect Support Audit Trail",
            "View immutable audit log of support actions, denials, and mutations.",
            "HIGH",
            true,
            List.of("GLOBAL", "COMPANY")
    );

    private final String permissionId;
    private final String domain;
    private final String action;
    private final String displayName;
    private final String description;
    private final String sensitivity;
    private final boolean requiresAudit;
    private final List<String> supportedScopes;

    private static final Map<String, SupportPermission> BY_PERMISSION_ID = new HashMap<>();

    static {
        for (SupportPermission permission : values()) {
            BY_PERMISSION_ID.put(permission.permissionId, permission);
        }
    }

    SupportPermission(
            String permissionId,
            String domain,
            String action,
            String displayName,
            String description,
            String sensitivity,
            boolean requiresAudit,
            List<String> supportedScopes
    ) {
        this.permissionId = permissionId;
        this.domain = domain;
        this.action = action;
        this.displayName = displayName;
        this.description = description;
        this.sensitivity = sensitivity;
        this.requiresAudit = requiresAudit;
        this.supportedScopes = supportedScopes;
    }

    public static Optional<SupportPermission> fromPermissionId(String permissionId) {
        if (permissionId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_PERMISSION_ID.get(permissionId.trim().toLowerCase(Locale.ROOT)));
    }

    public static boolean isValidPermissionId(String permissionId) {
        if (permissionId == null) {
            return false;
        }
        return BY_PERMISSION_ID.containsKey(permissionId.trim().toLowerCase(Locale.ROOT));
    }

    public boolean isMutation() {
        return !"READ".equalsIgnoreCase(this.action);
    }

    public boolean isHighRisk() {
        return "HIGH".equalsIgnoreCase(this.sensitivity) || "CRITICAL".equalsIgnoreCase(this.sensitivity);
    }
}

