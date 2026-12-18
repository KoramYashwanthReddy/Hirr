-- Retire Support/Trust/Incident tables with no Java references after static
-- dependency review through V1_62. Do not use CASCADE: any unexpected live
-- database dependency must stop this migration.
-- Four candidate parents are intentionally retained because Java-mapped
-- support tables reference them: support_business_schedules,
-- support_holiday_calendars, support_permissions, and
-- support_ticket_subcategories.

-- Child and leaf tables first.
DROP TABLE IF EXISTS support_access_denials;
DROP TABLE IF EXISTS support_agent_availability;
DROP TABLE IF EXISTS support_agent_skills;
DROP TABLE IF EXISTS support_availability_history;
DROP TABLE IF EXISTS support_breach_investigation_history;
DROP TABLE IF EXISTS support_calendar_holidays;
DROP TABLE IF EXISTS support_channel_identities;
DROP TABLE IF EXISTS support_consumer_inbox;
DROP TABLE IF EXISTS support_conversation_continuity_links;
DROP TABLE IF EXISTS support_corrective_action_history;
DROP TABLE IF EXISTS support_dead_letter_events;
DROP TABLE IF EXISTS support_delivery_attempts;
DROP TABLE IF EXISTS support_delivery_retry_policies;
DROP TABLE IF EXISTS support_escalation_history;
DROP TABLE IF EXISTS support_escalation_levels;
DROP TABLE IF EXISTS support_identity_conflicts;
DROP TABLE IF EXISTS support_outbox_events;
DROP TABLE IF EXISTS support_priority_matrix_rules;
DROP TABLE IF EXISTS support_queue_memberships;
DROP TABLE IF EXISTS support_routing_rules;
DROP TABLE IF EXISTS support_schedule_operating_periods;
DROP TABLE IF EXISTS support_skills;
DROP TABLE IF EXISTS support_sla_commitments;
DROP TABLE IF EXISTS support_sla_policy_versions;
DROP TABLE IF EXISTS support_ticket_custom_field_values;
DROP TABLE IF EXISTS support_ticket_follow_ups;
DROP TABLE IF EXISTS support_ticket_impacts;
DROP TABLE IF EXISTS support_ticket_ownership_history;
DROP TABLE IF EXISTS support_ticket_priorities;
DROP TABLE IF EXISTS support_ticket_resolution_confirmations;
DROP TABLE IF EXISTS support_ticket_routing_history;
DROP TABLE IF EXISTS support_ticket_severities;
DROP TABLE IF EXISTS support_ticket_sla_assignments;
DROP TABLE IF EXISTS support_ticket_tag_associations;
DROP TABLE IF EXISTS support_ticket_urgencies;

-- Parent tables after their dependent candidate tables.
DROP TABLE IF EXISTS support_admin_audit_logs;
DROP TABLE IF EXISTS support_communication_deliveries;
DROP TABLE IF EXISTS support_corrective_actions;
DROP TABLE IF EXISTS support_breach_investigations;
DROP TABLE IF EXISTS support_custom_field_definitions;
DROP TABLE IF EXISTS support_escalation_instances;
DROP TABLE IF EXISTS support_escalation_policies;
DROP TABLE IF EXISTS support_internal_notes;
DROP TABLE IF EXISTS support_ticket_tags;
DROP TABLE IF EXISTS support_admin_domain_registry;
