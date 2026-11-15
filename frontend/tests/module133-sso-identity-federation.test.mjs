/**
 * Acceptance Tests: Module 133 — Enterprise Single Sign-On, Identity Federation & Automated User Provisioning
 * Invariants: INV-SSO-01 through INV-SSO-08
 */

import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

describe('Module 133 — Enterprise Single Sign-On & Directory Synchronization Acceptance Tests', () => {

    // -------------------------------------------------------------------------
    // Suite 1: Architecture Catalog & Governance Invariants
    // -------------------------------------------------------------------------
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/sso-identity-federation-user-provisioning-catalog.json');
        let catalog;

        test('AC-01: Architecture catalog exists with valid system, phase 29, MODULE-133 identity, and ACTIVE status', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog JSON must exist');
            const raw = fs.readFileSync(catalogPath, 'utf8');
            catalog = JSON.parse(raw);

            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 29);
            assert.equal(catalog.module.code, 'MODULE-133');
            assert.equal(catalog.module.status, 'ACTIVE');
        });

        test('AC-02: Governance defines invariants INV-SSO-01 through INV-SSO-08 with enforcement specifications', () => {
            const raw = fs.readFileSync(catalogPath, 'utf8');
            const cat = JSON.parse(raw);
            assert.ok(cat.governance.invariants, 'Invariants must be specified');
            assert.equal(cat.governance.invariants.length, 8);

            const codes = cat.governance.invariants.map(inv => inv.code);
            for (let i = 1; i <= 8; i++) {
                const code = `INV-SSO-0${i}`;
                assert.ok(codes.includes(code), `Invariant ${code} must be defined`);
            }
        });

        test('AC-03: Catalog specifies supported identity providers (Okta, Entra, Google Workspace, Generic OIDC)', () => {
            const raw = fs.readFileSync(catalogPath, 'utf8');
            const cat = JSON.parse(raw);
            const idpTypes = cat.governance.supportedIdps.map(idp => idp.type);
            assert.ok(idpTypes.includes('OKTA'));
            assert.ok(idpTypes.includes('MICROSOFT_ENTRA'));
            assert.ok(idpTypes.includes('GOOGLE_WORKSPACE'));
            assert.ok(idpTypes.includes('OIDC_GENERIC'));
        });

        test('AC-04: Catalog specifies SCIM 2.0 protocol support and enforcement modes', () => {
            const raw = fs.readFileSync(catalogPath, 'utf8');
            const cat = JSON.parse(raw);
            assert.equal(cat.governance.scimVersion, '2.0');
            assert.ok(cat.governance.enforcementModes.includes('OPTIONAL'));
            assert.ok(cat.governance.enforcementModes.includes('REQUIRED_FOR_MEMBERS'));
            assert.ok(cat.governance.enforcementModes.includes('DISABLED'));
        });

        test('AC-05: Implementation map documents OIDC authorization code flow, PKCE, SCIM, and Auditor Guard', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module133-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('INV-SSO-01'));
            assert.ok(content.includes('INV-SSO-08'));
            assert.ok(content.includes('app_sso_'));
            assert.ok(content.includes('SCIM 2.0'));
        });
    });

    // -------------------------------------------------------------------------
    // Suite 2: Database Migration V295_47 & Relational Schema
    // -------------------------------------------------------------------------
    describe('Suite 2: Database Migration V295_47 & Relational Schema', () => {
        const sqlPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_47__enterprise_sso_identity_federation_user_provisioning.sql');
        let sqlContent;

        test('AC-06: Database migration V295_47 defines all 6 app_sso_* relational tables', () => {
            assert.ok(fs.existsSync(sqlPath), 'V295_47 SQL must exist');
            sqlContent = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_configurations'));
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_auth_transactions'));
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_federated_identities'));
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_role_mappings'));
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_scim_credentials'));
            assert.ok(sqlContent.includes('CREATE TABLE IF NOT EXISTS app_sso_audit_ledger'));
        });

        test('AC-07: Migration defines indices on domains, transaction states, external subjects, and token hashes', () => {
            assert.ok(sqlContent.includes('idx_sso_config_corporate_domain'));
            assert.ok(sqlContent.includes('idx_sso_tx_state'));
            assert.ok(sqlContent.includes('idx_sso_fed_email'));
            assert.ok(sqlContent.includes('idx_sso_scim_token_hash'));
            assert.ok(sqlContent.includes('uk_sso_config_company_domain'));
        });

        test('AC-08: Migration seeds baseline configurations, role mappings, and SCIM credentials', () => {
            assert.ok(sqlContent.includes('SSO-CFG-TECHCORP'));
            assert.ok(sqlContent.includes('SSO-CFG-GLOBALCORP'));
            assert.ok(sqlContent.includes('MAP-TECH-01'));
            assert.ok(sqlContent.includes('SCIM-CRED-TECH-01'));
        });

        test('AC-09: All 6 Java entities exist in com.hyrrapp.common.sso.entity matching SQL table names', () => {
            const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/entity');
            const expectedEntities = [
                'SsoConfigurationEntity.java',
                'SsoAuthTransactionEntity.java',
                'SsoFederatedIdentityEntity.java',
                'SsoRoleMappingEntity.java',
                'SsoScimCredentialEntity.java',
                'SsoAuditLedgerEntity.java'
            ];
            for (const file of expectedEntities) {
                assert.ok(fs.existsSync(path.join(entityDir, file)), `Entity ${file} must exist`);
            }
        });

        test('AC-10: All 6 Spring Data JPA repositories exist in com.hyrrapp.common.sso.repository', () => {
            const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/repository');
            const expectedRepos = [
                'SsoConfigurationRepository.java',
                'SsoAuthTransactionRepository.java',
                'SsoFederatedIdentityRepository.java',
                'SsoRoleMappingRepository.java',
                'SsoScimCredentialRepository.java',
                'SsoAuditLedgerRepository.java'
            ];
            for (const file of expectedRepos) {
                assert.ok(fs.existsSync(path.join(repoDir, file)), `Repository ${file} must exist`);
            }
        });
    });

    // -------------------------------------------------------------------------
    // Suite 3: Enterprise SSO Configuration & Domain Isolation
    // -------------------------------------------------------------------------
    describe('Suite 3: Enterprise SSO Configuration & Domain Isolation', () => {
        const serviceFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/service/impl/EnterpriseSsoServiceImpl.java');
        let serviceCode;

        test('AC-11: Service enforces corporate domain format and cross-tenant collision checks (INV-SSO-01)', () => {
            serviceCode = fs.readFileSync(serviceFile, 'utf8');
            assert.ok(serviceCode.includes('getCorporateDomain().contains(".")') || serviceCode.includes('getCorporateDomain() == null || !request.getCorporateDomain().contains(".")'));
            assert.ok(serviceCode.includes('Corporate domain') && serviceCode.includes('already bound to another enterprise tenant'));
        });

        test('AC-12: New configurations start in DRAFT status and mask client secrets', () => {
            assert.ok(serviceCode.includes('.status("DRAFT")'));
            assert.ok(serviceCode.includes('clientSecretMasked'));
            assert.ok(serviceCode.includes('enc:sha256:'));
        });

        test('AC-13: Configuration validation inspects HTTPS schemes for issuer, auth, token, and JWKS URIs', () => {
            assert.ok(serviceCode.includes('validateEndpointScheme'));
            assert.ok(serviceCode.includes('Issuer URI scheme valid'));
            assert.ok(serviceCode.includes('JWKS endpoint'));
        });

        test('AC-14: Activation requires VALIDATED state before transitioning to ACTIVE', () => {
            assert.ok(serviceCode.includes('Cannot activate SSO configuration before validation succeeds'));
            assert.ok(serviceCode.includes('.setStatus("ACTIVE")'));
        });

        test('AC-15: Summary metrics aggregate active configurations, federated identities, and enforcement mode', () => {
            assert.ok(serviceCode.includes('activeConfigurationsCount'));
            assert.ok(serviceCode.includes('totalFederatedIdentitiesCount'));
            assert.ok(serviceCode.includes('identitiesByIdpType'));
        });
    });

    // -------------------------------------------------------------------------
    // Suite 4: OIDC Authorization Code Flow, State, Nonce & PKCE
    // -------------------------------------------------------------------------
    describe('Suite 4: OIDC Authorization Code Flow, State, Nonce & PKCE', () => {
        const serviceFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/service/impl/EnterpriseSsoServiceImpl.java');
        let serviceCode;

        test('AC-16: initiateSso generates cryptographically secure state, nonce, and PKCE challenge (INV-SSO-02)', () => {
            serviceCode = fs.readFileSync(serviceFile, 'utf8');
            assert.ok(serviceCode.includes('generateSecureToken(32)'));
            assert.ok(serviceCode.includes('code_challenge_method=S256'));
            assert.ok(serviceCode.includes('calculateSha256Base64Url(codeVerifier)'));
        });

        test('AC-17: Transactions are stored with 10-minute expiry TTL and PENDING status', () => {
            assert.ok(serviceCode.includes('.plus(10, ChronoUnit.MINUTES)'));
            assert.ok(serviceCode.includes('.status("PENDING")'));
        });

        test('AC-18: Callback processing validates and consumes single-use state parameter', () => {
            assert.ok(serviceCode.includes('Invalid or replayed SSO state parameter'));
            assert.ok(serviceCode.includes('SSO authentication transaction has already been consumed'));
        });

        test('AC-19: Expired authentication transactions are rejected with SecurityException', () => {
            assert.ok(serviceCode.includes('SSO authentication transaction has expired'));
            assert.ok(serviceCode.includes('tx.setStatus("EXPIRED")'));
        });

        test('AC-20: Successful callback transitions transaction status to COMPLETED', () => {
            assert.ok(serviceCode.includes('tx.setStatus("COMPLETED")'));
        });
    });

    // -------------------------------------------------------------------------
    // Suite 5: Federated Identity Mapping, JIT Provisioning & Non-Privilege Escalation
    // -------------------------------------------------------------------------
    describe('Suite 5: Federated Identity Mapping, JIT Provisioning & Non-Privilege Escalation', () => {
        const serviceFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/service/impl/EnterpriseSsoServiceImpl.java');
        let serviceCode;

        test('AC-21: External identity mapping uses stable compound key (configId, externalSubject) (INV-SSO-04)', () => {
            serviceCode = fs.readFileSync(serviceFile, 'utf8');
            assert.ok(serviceCode.includes('findByConfigIdAndExternalSubject'));
            assert.ok(serviceCode.includes('federatedIdentityId'));
        });

        test('AC-22: JIT provisioning creates User with unguessable password and USER role', () => {
            assert.ok(serviceCode.includes('.role(Role.USER)'));
            assert.ok(serviceCode.includes('passwordEncoder.encode(UUID.randomUUID().toString())'));
        });

        test('AC-23: User deactivation or suspension prevents federated session establishment', () => {
            assert.ok(serviceCode.includes('HirrApp user account is inactive or suspended'));
        });

        test('AC-24: Non-privilege escalation guard bars mapping external groups to SUPER_ADMIN (INV-SSO-05)', () => {
            assert.ok(serviceCode.includes('Privilege Escalation Barred'));
            assert.ok(serviceCode.includes('SUPER_ADMIN'));
        });

        test('AC-25: Company membership is provisioned with default role (INTERVIEWER/RECRUITER) without admin escalation', () => {
            assert.ok(serviceCode.includes('companyMemberRepository.existsByCompanyIdAndUserId'));
            assert.ok(serviceCode.includes('CompanyRole.INTERVIEWER'));
        });
    });

    // -------------------------------------------------------------------------
    // Suite 6: SCIM 2.0 Directory Synchronization & Bearer Credential Security
    // -------------------------------------------------------------------------
    describe('Suite 6: SCIM 2.0 Directory Synchronization & Bearer Credential Security', () => {
        const serviceFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/service/impl/EnterpriseSsoServiceImpl.java');
        const scimController = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/controller/ScimProvisioningController.java');
        let serviceCode, controllerCode;

        test('AC-26: generateScimCredential produces raw token once and persists SHA-256 hash (INV-SSO-07)', () => {
            serviceCode = fs.readFileSync(serviceFile, 'utf8');
            assert.ok(serviceCode.includes('tokenHashSha256'));
            assert.ok(serviceCode.includes('scim_live_'));
            assert.ok(serviceCode.includes('tokenPreview'));
        });

        test('AC-27: ScimProvisioningController validates Authorization: Bearer <token>', () => {
            controllerCode = fs.readFileSync(scimController, 'utf8');
            assert.ok(controllerCode.includes('Authorization: Bearer <token>'));
            assert.ok(controllerCode.includes('validateScimBearerToken'));
        });

        test('AC-28: scimGetServiceProviderConfig returns standard SCIM 2.0 discovery specification', () => {
            const dtoCode = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/dto/ScimServiceProviderConfigDto.java'), 'utf8');
            assert.ok(dtoCode.includes('urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig'));
            assert.ok(serviceCode.includes('oauthbearertoken'));
        });

        test('AC-29: scimCreateUser and scimPatchUser handle provisioning and suspension idempotently', () => {
            assert.ok(serviceCode.includes('scimCreateUser'));
            assert.ok(serviceCode.includes('CompanyMemberStatus.SUSPENDED'));
            assert.ok(serviceCode.includes('SCIM_USER_PATCHED'));
        });

        test('AC-30: Deactivated SCIM users do not delete recruitment or company records', () => {
            assert.ok(serviceCode.includes('user.setActive(false)'));
            assert.ok(!serviceCode.includes('userRepository.delete('));
        });
    });

    // -------------------------------------------------------------------------
    // Suite 7: Auditor Zero-Mutation Guard, REST Endpoints & Inclusive UX Console
    // -------------------------------------------------------------------------
    describe('Suite 7: Auditor Zero-Mutation Guard, REST Endpoints & Inclusive UX Console', () => {
        const controllerFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/sso/controller/EnterpriseSsoController.java');
        const evaluatorFile = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const consoleHtml = path.join(projectRoot, 'frontend/app/support-sso/index.html');
        let ctrlCode, evalCode, htmlContent;

        test('AC-31: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard for SSO and SCIM (INV-SSO-08)', () => {
            evalCode = fs.readFileSync(evaluatorFile, 'utf8');
            assert.ok(evalCode.includes('canManageCompanySso'));
            assert.ok(evalCode.includes('canManageScimCredentials'));
            assert.ok(evalCode.includes('Auditor Zero-Mutation Guard: Auditor') && evalCode.includes('denied SSO management'));
        });

        test('AC-32: EnterpriseSsoController exposes 15+ REST endpoints with ApiResponse wrapping', () => {
            ctrlCode = fs.readFileSync(controllerFile, 'utf8');
            assert.ok(ctrlCode.includes('/api/v1/company/{companyId}/sso/config'));
            assert.ok(ctrlCode.includes('/api/v1/sso/initiate'));
            assert.ok(ctrlCode.includes('/api/v1/sso/callback'));
            assert.ok(ctrlCode.includes('/api/v1/company/{companyId}/sso/role-mappings'));
            assert.ok(ctrlCode.includes('/api/v1/company/{companyId}/sso/scim-credentials'));
        });

        test('AC-33: Console HTML enforces landmark regions (<header>, <nav>, <main>, <footer>) and skip link', () => {
            htmlContent = fs.readFileSync(consoleHtml, 'utf8');
            assert.ok(htmlContent.includes('<header class="sso-header">'));
            assert.ok(htmlContent.includes('<nav class="tabs-nav"'));
            assert.ok(htmlContent.includes('<main id="main-content"'));
            assert.ok(htmlContent.includes('<footer class="sso-footer">') && htmlContent.includes('</footer>'));
            assert.ok(htmlContent.includes('href="#main-content" class="skip-link"'));
        });

        test('AC-34: Console tab navigation enforces ARIA roles (role="tablist", role="tab", role="tabpanel")', () => {
            assert.ok(htmlContent.includes('role="tablist"'));
            assert.ok(htmlContent.includes('role="tab"'));
            assert.ok(htmlContent.includes('role="tabpanel"'));
            assert.ok(htmlContent.includes('aria-controls='));
            assert.ok(htmlContent.includes('aria-selected='));
        });

        test('AC-35: Modal dialogs enforce accessibility (role="dialog", aria-modal="true", aria-labelledby)', () => {
            assert.ok(htmlContent.includes('role="dialog"'));
            assert.ok(htmlContent.includes('aria-modal="true"'));
            assert.ok(htmlContent.includes('aria-labelledby="title-create-config"'));
            assert.ok(htmlContent.includes('aria-labelledby="title-scim-result"'));
        });
    });
});
