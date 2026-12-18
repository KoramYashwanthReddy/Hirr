-- Sanitized demonstration seed data for local HirrApp evaluation.
-- Contains ZERO real user PII, credentials, or production identifiers.
-- Review and run against a local PostgreSQL development database only.

INSERT INTO companies (id, name, slug)
VALUES (90001, 'Acme Demo Corp', 'acme-demo-corp')
ON CONFLICT DO NOTHING;

INSERT INTO users (id, email, role)
VALUES
  (90001, 'demo.candidate@example.com', 'USER'),
  (90002, 'demo.recruiter@example.com', 'RECRUITER')
ON CONFLICT DO NOTHING;
