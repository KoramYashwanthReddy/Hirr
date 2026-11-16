-- Remove fixed demo attachment metadata that was historically inserted by V250_1.
-- These rows pointed to placeholder storage objects and asserted a clean scan result.
DELETE FROM support_attachments
WHERE attachment_id IN ('ATT-HIRR-001', 'ATT-HIRR-002', 'ATT-HIRR-003');
