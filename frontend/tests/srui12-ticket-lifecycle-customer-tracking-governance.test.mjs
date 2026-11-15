import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-12 Support Ticket, Lifecycle & Customer Tracking UI Integration Governance', () => {

    it('Suite 1: Ticket List, Pagination & Sorting Integration', () => {
        // 1. Company owner tickets.js & tickets.api.js
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');
        const coHtml = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.html'), 'utf8');

        assert.strictEqual(coApi.includes('/api/v1/support/customer/tickets'), true, 'API client must query real tickets endpoint');
        assert.strictEqual(coApi.includes('/api/v1/support/customer/tickets/search'), true, 'API client must support search/filter endpoint');
        assert.strictEqual(coJs.includes('sortField'), true, 'tickets.js must track sortField state');
        assert.strictEqual(coJs.includes('sortDirection'), true, 'tickets.js must track sortDirection state');
        assert.strictEqual(coHtml.includes('id="co-filter-sort"'), true, 'tickets.html must define sort dropdown');
        assert.strictEqual(coHtml.includes('value="updatedAt:DESC"'), true, 'tickets.html must support sorting by recently updated');
        assert.strictEqual(coHtml.includes('value="createdAt:DESC"'), true, 'tickets.html must support sorting by newest first');
        assert.strictEqual(coHtml.includes('id="co-pag-prev"'), true, 'tickets.html must have previous page button');
        assert.strictEqual(coHtml.includes('id="co-pag-next"'), true, 'tickets.html must have next page button');
        assert.strictEqual(coJs.includes('updatePaginationDisplay'), true, 'tickets.js must update pagination controls dynamically');

        // 2. Candidate help.js & customer-support-portal.api.js
        const userJs = fs.readFileSync(path.resolve('frontend/app/user/help/help.js'), 'utf8');
        const userApi = fs.readFileSync(path.resolve('frontend/app/user/help/customer-support-portal.api.js'), 'utf8');

        assert.strictEqual(userApi.includes('/api/v1/support/customer/tickets/search'), true, 'Customer support API must search tickets');
        assert.strictEqual(userJs.includes('executeCustomerTicketSearch'), true, 'help.js must execute ticket search');
        assert.strictEqual(userJs.includes('updatePaginationDisplay'), true, 'help.js must handle pagination');
    });

    it('Suite 2: Ticket Detail, Resolution Details & Customer-Safe Activity', () => {
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coHtml = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.html'), 'utf8');

        // Detail elements in company owner
        assert.strictEqual(coHtml.includes('id="co-ticket-details-panel"'), true, 'tickets.html must define ticket details panel');
        assert.strictEqual(coHtml.includes('id="co-td-resolution-box"'), true, 'tickets.html must have resolution box');
        assert.strictEqual(coHtml.includes('id="co-td-resolution-text"'), true, 'tickets.html must have resolution text container');
        assert.strictEqual(coJs.includes('renderResolutionDetails'), true, 'tickets.js must implement renderResolutionDetails');

        // Verify confidentiality: Zero internal note exposure
        assert.strictEqual(coHtml.includes('Shift+Tab to switch to Internal Note'), false, 'tickets.html must NOT expose internal note hints');
        assert.strictEqual(coHtml.includes('/api/v1/support/tickets/{ticketReference}/notes'), false, 'tickets.html must NOT call staff notes endpoint');
        assert.strictEqual(coJs.includes('/notes'), false, 'tickets.js must NOT reference staff notes endpoint');

        // User help details verification
        const userHtml = fs.readFileSync(path.resolve('frontend/app/user/help/help.html'), 'utf8');
        const userJs = fs.readFileSync(path.resolve('frontend/app/user/help/help.js'), 'utf8');

        assert.strictEqual(userHtml.includes('id="hlp-timeline-modal"'), true, 'help.html must have timeline modal');
        assert.strictEqual(userHtml.includes('id="timeline-resolution-box"'), true, 'help.html must have resolution display box');
        assert.strictEqual(userJs.includes('openTicketTimelineViewer'), true, 'help.js must open ticket timeline viewer');
    });

    it('Suite 3: Ticket Lifecycle State Machine & Mutation Actions', () => {
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coHtml = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.html'), 'utf8');

        // API lifecycle endpoints
        assert.strictEqual(coApi.includes('/lifecycle-options'), true, 'tickets.api.js must fetch lifecycle options');
        assert.strictEqual(coApi.includes('/reopen'), true, 'tickets.api.js must post to /reopen');
        assert.strictEqual(coApi.includes('/cancel'), true, 'tickets.api.js must post to /cancel');
        assert.strictEqual(coApi.includes('/follow-ups'), true, 'tickets.api.js must post to /follow-ups');
        assert.strictEqual(coApi.includes('/resolution-confirmations'), true, 'tickets.api.js must post to /resolution-confirmations');

        // Lifecycle controls in HTML
        assert.strictEqual(coHtml.includes('id="co-btn-reopen-ticket"'), true, 'tickets.html must have reopen button');
        assert.strictEqual(coHtml.includes('id="co-btn-followup-ticket"'), true, 'tickets.html must have followup button');
        assert.strictEqual(coHtml.includes('id="co-btn-cancel-ticket"'), true, 'tickets.html must have cancel button');
        assert.strictEqual(coHtml.includes('id="co-btn-confirm-resolution"'), true, 'tickets.html must have confirm resolution button');
        assert.strictEqual(coHtml.includes('id="co-lifecycle-modal"'), true, 'tickets.html must have lifecycle action modal');

        // Lifecycle handler in JS
        assert.strictEqual(coJs.includes('setupLifecycleControls'), true, 'tickets.js must setup lifecycle controls');
        assert.strictEqual(coJs.includes('renderLifecycleActionButtons'), true, 'tickets.js must dynamically render lifecycle buttons');
        assert.strictEqual(coJs.includes('submitBtn.disabled = true'), true, 'tickets.js must prevent duplicate lifecycle submissions');
        assert.strictEqual(coJs.includes('idempotencyKey'), true, 'tickets.js must generate idempotency keys');
    });

    it('Suite 4: Company Context Isolation & Stale Data Guard', () => {
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');

        // Verify absence of mock data
        assert.strictEqual(coApi.includes('TCK-8812'), false, 'tickets.api.js must NOT contain mock ticket TCK-8812');
        assert.strictEqual(coApi.includes('TCK-8740'), false, 'tickets.api.js must NOT contain mock ticket TCK-8740');
        assert.strictEqual(coJs.includes('TICKETS_DATA_MAP'), false, 'tickets.js must NOT contain mock TICKETS_DATA_MAP');

        // Verify storage listener for company context change
        assert.strictEqual(coJs.includes('setupCompanyStorageListener'), true, 'tickets.js must listen to company storage changes');
        assert.strictEqual(coJs.includes('getActiveCompanyId'), true, 'tickets.js must resolve active company ID');
    });

    it('Suite 5: Company Owner Four-File Rule & Architecture Boundaries', () => {
        const coDir = path.resolve('frontend/app/company-owner/tickets');
        const files = fs.readdirSync(coDir);

        assert.strictEqual(files.length, 4, 'Company owner tickets feature folder MUST contain exactly 4 files');
        assert.deepStrictEqual(files.sort(), ['tickets.api.js', 'tickets.css', 'tickets.html', 'tickets.js'].sort(),
            'Four-file rule must strictly enforce tickets.api.js, tickets.css, tickets.html, and tickets.js');
    });
});

