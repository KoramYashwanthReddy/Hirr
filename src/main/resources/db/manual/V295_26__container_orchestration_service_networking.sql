-- ==============================================================================================
-- HIRRAPP MODULE 112: CONTAINER ORCHESTRATION, SERVICE NETWORKING & ENVIRONMENT PROMOTION
-- Phase 23: Delivery, Integration & Migration
-- Migration: V295_26
-- ==============================================================================================

-- 1. Support Orchestration Clusters Table
CREATE TABLE IF NOT EXISTS support_orchestration_clusters (
    id BIGSERIAL PRIMARY KEY,
    cluster_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    orchestration_type VARCHAR(64) NOT NULL DEFAULT 'DOCKER_COMPOSE',
    environment VARCHAR(64) NOT NULL DEFAULT 'DEVELOPMENT',
    status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    node_count INT NOT NULL DEFAULT 1,
    active_services_count INT NOT NULL DEFAULT 1,
    network_mode VARCHAR(64) NOT NULL DEFAULT 'BRIDGE_ISOLATED',
    description VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_orch_clust_id ON support_orchestration_clusters (cluster_id);
CREATE INDEX IF NOT EXISTS idx_orch_clust_env ON support_orchestration_clusters (environment);
CREATE INDEX IF NOT EXISTS idx_orch_clust_status ON support_orchestration_clusters (status);

-- 2. Support Container Services Table
CREATE TABLE IF NOT EXISTS support_container_services (
    id BIGSERIAL PRIMARY KEY,
    service_id VARCHAR(64) NOT NULL UNIQUE,
    cluster_id VARCHAR(64) NOT NULL,
    service_name VARCHAR(128) NOT NULL,
    image_reference VARCHAR(255) NOT NULL,
    image_digest VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL DEFAULT 'DEVELOPMENT',
    container_port INT NOT NULL DEFAULT 8080,
    host_port INT,
    run_as_user VARCHAR(64) NOT NULL DEFAULT '10001:10001',
    cpu_limit VARCHAR(32) NOT NULL DEFAULT '2000m',
    memory_limit VARCHAR(32) NOT NULL DEFAULT '1536Mi',
    replicas INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    health_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    liveness_probe_path VARCHAR(128) NOT NULL DEFAULT '/actuator/health/liveness',
    readiness_probe_path VARCHAR(128) NOT NULL DEFAULT '/actuator/health/readiness',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_orch_svc_id ON support_container_services (service_id);
CREATE INDEX IF NOT EXISTS idx_orch_svc_clust ON support_container_services (cluster_id);
CREATE INDEX IF NOT EXISTS idx_orch_svc_env ON support_container_services (target_environment);
CREATE INDEX IF NOT EXISTS idx_orch_svc_status ON support_container_services (status);

-- 3. Support Network Policies Table (Private Boundaries & Restricted Ingress/Egress)
CREATE TABLE IF NOT EXISTS support_network_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    target_service_id VARCHAR(64) NOT NULL,
    policy_type VARCHAR(32) NOT NULL DEFAULT 'INGRESS_EGRESS',
    allowed_ingress_sources VARCHAR(255) NOT NULL DEFAULT 'api-gateway,prometheus',
    allowed_egress_destinations VARCHAR(255) NOT NULL DEFAULT 'postgres,redis,kube-dns',
    allowed_ports VARCHAR(128) NOT NULL DEFAULT '8080,5432,6379',
    tls_required BOOLEAN NOT NULL DEFAULT TRUE,
    is_public_exposure BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENFORCED',
    description VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_orch_netpol_id ON support_network_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_orch_netpol_svc ON support_network_policies (target_service_id);
CREATE INDEX IF NOT EXISTS idx_orch_netpol_status ON support_network_policies (status);

-- 4. Support Environment Promotions Table (Immutable Artifact Promotion)
CREATE TABLE IF NOT EXISTS support_environment_promotions (
    id BIGSERIAL PRIMARY KEY,
    promotion_id VARCHAR(64) NOT NULL UNIQUE,
    artifact_id VARCHAR(64) NOT NULL,
    image_digest VARCHAR(64) NOT NULL,
    source_environment VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL,
    promotion_strategy VARCHAR(64) NOT NULL DEFAULT 'ROLLING_UPDATE',
    initiated_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approved_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    previous_image_digest VARCHAR(64),
    verification_passed BOOLEAN NOT NULL DEFAULT FALSE,
    failure_reason VARCHAR(500),
    correlation_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_orch_prom_id ON support_environment_promotions (promotion_id);
CREATE INDEX IF NOT EXISTS idx_orch_prom_art ON support_environment_promotions (artifact_id);
CREATE INDEX IF NOT EXISTS idx_orch_prom_target ON support_environment_promotions (target_environment);
CREATE INDEX IF NOT EXISTS idx_orch_prom_status ON support_environment_promotions (status);

-- 5. Seed Initial Data
INSERT INTO support_orchestration_clusters (cluster_id, name, orchestration_type, environment, status, node_count, active_services_count, network_mode, description)
VALUES 
('CLUSTER-DEV-LOCAL', 'Local Docker Compose Environment', 'DOCKER_COMPOSE', 'DEVELOPMENT', 'HEALTHY', 1, 3, 'BRIDGE_ISOLATED', 'Local developer single-node container runtime'),
('CLUSTER-STAGING-01', 'Staging Verification Cluster', 'KUBERNETES', 'STAGING', 'HEALTHY', 3, 3, 'OVERLAY_ENCRYPTED', 'Staging pre-production verification cluster'),
('CLUSTER-PROD-01', 'Production Enterprise Cluster', 'KUBERNETES', 'PRODUCTION', 'HEALTHY', 5, 3, 'OVERLAY_ENCRYPTED', 'Production high-availability enterprise cluster')
ON CONFLICT (cluster_id) DO NOTHING;

INSERT INTO support_container_services (service_id, cluster_id, service_name, image_reference, image_digest, target_environment, container_port, host_port, run_as_user, cpu_limit, memory_limit, replicas, status, health_status, liveness_probe_path, readiness_probe_path)
VALUES
('SVC-BACKEND-PROD', 'CLUSTER-PROD-01', 'hyrrapp-backend', 'hyrrapp:1.25.0', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'PRODUCTION', 8080, NULL, '10001:10001', '2000m', '1536Mi', 2, 'RUNNING', 'HEALTHY', '/actuator/health/liveness', '/actuator/health/readiness'),
('SVC-POSTGRES-PROD', 'CLUSTER-PROD-01', 'hyrrapp-postgres', 'postgres:16-alpine', 'a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f708192a3b4c5d6e7f8091', 'PRODUCTION', 5432, NULL, '70:70', '4000m', '4096Mi', 1, 'RUNNING', 'HEALTHY', 'pg_isready', 'pg_isready'),
('SVC-REDIS-PROD', 'CLUSTER-PROD-01', 'hyrrapp-redis', 'redis:7-alpine', 'b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f708192a3b4c5d6e7f8091a2', 'PRODUCTION', 6379, NULL, '999:999', '1000m', '1024Mi', 1, 'RUNNING', 'HEALTHY', 'redis-cli ping', 'redis-cli ping'),
('SVC-BACKEND-STAGING', 'CLUSTER-STAGING-01', 'hyrrapp-backend-staging', 'hyrrapp:1.25.0', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'STAGING', 8080, 8080, '10001:10001', '1000m', '1024Mi', 1, 'RUNNING', 'HEALTHY', '/actuator/health/liveness', '/actuator/health/readiness')
ON CONFLICT (service_id) DO NOTHING;

INSERT INTO support_network_policies (policy_id, name, target_service_id, policy_type, allowed_ingress_sources, allowed_egress_destinations, allowed_ports, tls_required, is_public_exposure, status, description)
VALUES
('NETPOL-BACKEND-PROD', 'Backend Ingress and Egress Policy', 'SVC-BACKEND-PROD', 'INGRESS_EGRESS', 'ingress-controller,prometheus', 'postgres,redis,kube-dns', '8080', TRUE, FALSE, 'ENFORCED', 'Allows HTTP traffic from Ingress and internal egress to DB and Redis'),
('NETPOL-POSTGRES-PROD', 'PostgreSQL Private Isolation Policy', 'SVC-POSTGRES-PROD', 'INGRESS', 'hyrrapp-backend', 'none', '5432', FALSE, FALSE, 'ENFORCED', 'Strictly limits database access to internal backend pods only; no public exposure'),
('NETPOL-REDIS-PROD', 'Redis Cache Private Isolation Policy', 'SVC-REDIS-PROD', 'INGRESS', 'hyrrapp-backend', 'none', '6379', FALSE, FALSE, 'ENFORCED', 'Strictly limits Redis access to internal backend pods only; no public exposure')
ON CONFLICT (policy_id) DO NOTHING;

INSERT INTO support_environment_promotions (promotion_id, artifact_id, image_digest, source_environment, target_environment, promotion_strategy, initiated_by, approved_by, approved_at, status, previous_image_digest, verification_passed, correlation_id, completed_at)
VALUES
('PROM-SEED-001', 'ART-1.25.0', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'DEVELOPMENT', 'STAGING', 'STANDARD_REPLACEMENT', 'system', 'system', CURRENT_TIMESTAMP, 'SUCCESSFUL', NULL, TRUE, 'CORR-SEED-STAGING', CURRENT_TIMESTAMP),
('PROM-SEED-002', 'ART-1.25.0', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'STAGING', 'PRODUCTION', 'ROLLING_UPDATE', 'lead_release_engineer', 'platform_architect', CURRENT_TIMESTAMP, 'SUCCESSFUL', 'c1d2e3f4a5b6c7d8e9f0a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4', TRUE, 'CORR-SEED-PROD', CURRENT_TIMESTAMP)
ON CONFLICT (promotion_id) DO NOTHING;

