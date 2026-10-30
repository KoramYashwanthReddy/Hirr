-- =========================================================================
-- V116_1__candidate_interview_prep_resource_library_and_practice_tracker.sql
-- Module 52: Interview Preparation, Resource Library & Practice Tracker
-- =========================================================================

-- 1. Candidate Interview Preparation Plans
CREATE TABLE IF NOT EXISTS candidate_interview_prep_plans (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    job_application_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    target_completion_date TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    template_applied VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipp_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipp_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_cipp_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cipp_candidate_status ON candidate_interview_prep_plans(candidate_user_id, status);
CREATE INDEX IF NOT EXISTS idx_cipp_interview ON candidate_interview_prep_plans(interview_id);
CREATE INDEX IF NOT EXISTS idx_cipp_application ON candidate_interview_prep_plans(job_application_id);
COMMENT ON TABLE candidate_interview_prep_plans IS 'Module 52: Candidate-controlled interview preparation plans and milestones';

-- 2. Candidate Checklist Items
CREATE TABLE IF NOT EXISTS candidate_interview_prep_checklist_items (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    due_date TIMESTAMPTZ,
    display_order INT NOT NULL DEFAULT 0,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipc_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipc_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cipc_plan_order ON candidate_interview_prep_checklist_items(plan_id, display_order);
CREATE INDEX IF NOT EXISTS idx_cipc_candidate_completed ON candidate_interview_prep_checklist_items(candidate_user_id, completed);
COMMENT ON TABLE candidate_interview_prep_checklist_items IS 'Module 52: Actionable checklist items for interview preparation';

-- 3. Preparation Resource Library
CREATE TABLE IF NOT EXISTS interview_prep_resources (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    resource_type VARCHAR(64) NOT NULL DEFAULT 'ARTICLE',
    content_or_url TEXT NOT NULL,
    estimated_read_time_minutes INT DEFAULT 10,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ipr_category_published ON interview_prep_resources(category, is_published);
CREATE INDEX IF NOT EXISTS idx_ipr_featured ON interview_prep_resources(is_featured);
COMMENT ON TABLE interview_prep_resources IS 'Module 52: Curated articles, guides, and templates for interview preparation';

-- 4. Candidate Resource Bookmarks
CREATE TABLE IF NOT EXISTS candidate_prep_resource_bookmarks (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    resource_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cprb_user_resource UNIQUE (candidate_user_id, resource_id),
    CONSTRAINT fk_cprb_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cprb_resource FOREIGN KEY (resource_id) REFERENCES interview_prep_resources(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cprb_user ON candidate_prep_resource_bookmarks(candidate_user_id);
COMMENT ON TABLE candidate_prep_resource_bookmarks IS 'Module 52: Candidate-bookmarked interview preparation resources';

-- 5. Candidate Private Notes
CREATE TABLE IF NOT EXISTS candidate_interview_private_notes (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    plan_id BIGINT,
    interview_id BIGINT,
    job_application_id BIGINT,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipn_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipn_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipn_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL,
    CONSTRAINT fk_cipn_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cipn_candidate ON candidate_interview_private_notes(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_cipn_plan ON candidate_interview_private_notes(plan_id);
CREATE INDEX IF NOT EXISTS idx_cipn_interview ON candidate_interview_private_notes(interview_id);
COMMENT ON TABLE candidate_interview_private_notes IS 'Module 52: Confidential candidate preparation notes, questions, and research';

-- 6. Practice Session Tracker
CREATE TABLE IF NOT EXISTS candidate_interview_practice_sessions (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    plan_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(255) NOT NULL,
    practice_category VARCHAR(64) NOT NULL DEFAULT 'GENERAL_REVISION',
    session_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    duration_minutes INT NOT NULL DEFAULT 30,
    topics_practiced TEXT,
    personal_reflection TEXT,
    self_reported_confidence VARCHAR(32) DEFAULT 'MEDIUM',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cips_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cips_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE SET NULL,
    CONSTRAINT fk_cips_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cips_candidate_date ON candidate_interview_practice_sessions(candidate_user_id, session_date DESC);
CREATE INDEX IF NOT EXISTS idx_cips_plan ON candidate_interview_practice_sessions(plan_id);
COMMENT ON TABLE candidate_interview_practice_sessions IS 'Module 52: Candidate-logged mock interviews, coding sessions, and behavioral rehearsals';

-- 7. Preparation Templates
CREATE TABLE IF NOT EXISTS candidate_interview_prep_templates (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    is_system_template BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id BIGINT,
    template_items_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipt_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cipt_visibility ON candidate_interview_prep_templates(is_system_template, created_by_user_id);
COMMENT ON TABLE candidate_interview_prep_templates IS 'Module 52: Curated system and custom candidate interview preparation templates';

-- Seed Curated System Templates
INSERT INTO candidate_interview_prep_templates (title, description, category, is_system_template, template_items_json)
VALUES 
(
    'Technical Software Engineer Interview Prep',
    'Comprehensive checklist for technical problem solving, coding drills, and system design rounds.',
    'TECHNICAL',
    TRUE,
    '[{"title":"Review Core Data Structures (Trees, Graphs, Hash Tables)","category":"TECHNICAL","description":"Focus on time/space trade-offs"},{"title":"Practice 3 LeetCode Medium/Hard algorithmic questions","category":"TECHNICAL","description":"Timebox each question to 25 minutes"},{"title":"Review Concurrency, Thread Safety, and Locking Models","category":"TECHNICAL","description":"Java Virtual Threads, ReentrantLock, synchronization"},{"title":"Prepare 2 Architecture Case Studies from Past Experience","category":"TECHNICAL","description":"Bottlenecks solved, trade-offs made"},{"title":"Formulate 3 Technical Questions for the Interviewer","category":"QUESTIONS_FOR_INTERVIEWER","description":"Engineering culture, technical debt strategy"}]'
),
(
    'Behavioral & STAR Method Interview Prep',
    'Structure answers for leadership, conflict resolution, project delivery, and cross-functional teamwork.',
    'BEHAVIORAL',
    TRUE,
    '[{"title":"Draft 5 STAR Stories (Situation, Task, Action, Result)","category":"BEHAVIORAL","description":"Include clear metrics and ownership"},{"title":"Prepare explanation for a significant failure and recovery","category":"BEHAVIORAL","description":"Highlight root cause analysis and takeaways"},{"title":"Research company culture principles and mission statement","category":"COMPANY_RESEARCH","description":"Align personal examples with organization values"},{"title":"Practice answering \"Tell me about yourself\" under 2 minutes","category":"BEHAVIORAL","description":"Concise professional narrative"},{"title":"Draft questions about team dynamics and growth trajectory","category":"QUESTIONS_FOR_INTERVIEWER","description":"Inquire about onboarding and team structure"}]'
),
(
    'System Design & Distributed Systems Prep',
    'Framework for high-level architecture, scalability, caching, reliability, and database partitioning.',
    'TECHNICAL',
    TRUE,
    '[{"title":"Review 4-Step System Design Blueprint","category":"TECHNICAL","description":"Requirements -> High Level Design -> Deep Dive -> Scale & Bottlenecks"},{"title":"Prepare Back-of-the-Envelope calculations framework","category":"TECHNICAL","description":"QPS, throughput, bandwidth, storage estimates"},{"title":"Deep dive on Caching Patterns and Invalidation (Redis/Memcached)","category":"TECHNICAL","description":"Cache-aside, write-through, write-behind"},{"title":"Review Database Sharding, Replication, and CAP theorem trade-offs","category":"TECHNICAL","description":"Relational vs NoSQL trade-offs"},{"title":"Review Message Brokers and Event-Driven Architectures (Kafka/RabbitMQ)","category":"TECHNICAL","description":"Ordering, delivery guarantees, consumer lag"}]'
),
(
    'Pre-Interview Logistics & Equipment Checklist',
    'Ensure seamless audio, video, workspace setup, and required documentation before interview day.',
    'LOGISTICS_EQUIPMENT',
    TRUE,
    '[{"title":"Test microphone, camera, and internet connection stability","category":"LOGISTICS_EQUIPMENT","description":"Confirm Zoom/Meet video and audio quality"},{"title":"Verify meeting link, dial-in credentials, and calendar time","category":"LOGISTICS_EQUIPMENT","description":"Check timezone alignment"},{"title":"Have a copy of resume and job description ready","category":"LOGISTICS_EQUIPMENT","description":"Printed or on second monitor"},{"title":"Silence phone and notification sounds","category":"LOGISTICS_EQUIPMENT","description":"Do Not Disturb mode"},{"title":"Prepare pen and paper for sketching diagrams and notes","category":"LOGISTICS_EQUIPMENT","description":"Keep within arm reach"}]'
);

-- Seed Curated Preparation Resources
INSERT INTO interview_prep_resources (title, description, category, resource_type, content_or_url, estimated_read_time_minutes, is_published, is_featured)
VALUES 
(
    'The Systematic STAR Method Guide for Behavioral Rounds',
    'Master the Situation, Task, Action, Result technique to deliver structured, high-impact answers in behavioral evaluations.',
    'BEHAVIORAL_PREPARATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/star-method-guide',
    8,
    TRUE,
    TRUE
),
(
    'Designing Distributed Systems: The 4-Step Technical Architecture Framework',
    'A step-by-step structural blueprint for tackling enterprise system design interviews with confidence and clarity.',
    'TECHNICAL_PREPARATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/system-design-blueprint',
    15,
    TRUE,
    TRUE
),
(
    'Deep Company Research: Beyond the About Us Page',
    'How to analyze 10-K filings, tech blogs, and product releases to formulate thoughtful questions that set you apart.',
    'COMPANY_RESEARCH',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/deep-company-research',
    10,
    TRUE,
    FALSE
),
(
    'Top 25 Questions Candidates Should Ask Prospective Employers',
    'Strategic, intelligent questions to uncover team velocity, engineering autonomy, technical debt, and managerial support.',
    'QUESTIONS_FOR_INTERVIEWER',
    'DOCUMENT_GUIDE',
    'https://hyrrapp.internal/resources/prep/strategic-candidate-questions',
    12,
    TRUE,
    TRUE
),
(
    'Virtual Interview Etiquette & Professional Setup Best Practices',
    'Lighting, camera framing, audio clarity, screen-sharing etiquette, and handling connectivity dropouts smoothly.',
    'INTERVIEW_ETIQUETTE',
    'DOCUMENT_GUIDE',
    'https://hyrrapp.internal/resources/prep/virtual-interview-etiquette',
    6,
    TRUE,
    FALSE
),
(
    'Navigating Technical Deep Dives and Whiteboard Communication',
    'How to talk out loud, explain trade-offs clearly, accept hints constructively, and avoid getting stuck.',
    'COMMUNICATION_AND_PRESENTATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/technical-deep-dives',
    10,
    TRUE,
    FALSE
);

