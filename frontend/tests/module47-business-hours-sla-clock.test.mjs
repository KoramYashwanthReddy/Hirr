/**
 * module47-business-hours-sla-clock.test.mjs
 * Module 47: Business Hours, Holiday Calendars & SLA Clock Management
 * Verification Suite covering AC-01 through AC-22
 */

import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT_DIR = process.cwd();

test('AC-01: Architecture Catalog Verification for Module 47', () => {
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/business-hours-sla-clock-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'business-hours-sla-clock-catalog.json must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, 'MODULE_47');
    assert.equal(content.name, 'Business Hours, Holiday Calendars & SLA Clock Management');
    assert.equal(content.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');
    assert.ok(Array.isArray(content.schedules?.seededSchedules), 'seededSchedules must be an array');
    assert.ok(content.schedules.seededSchedules.some(s => s.id === 'SCHED-GLOBAL-STANDARD'), 'Must contain SCHED-GLOBAL-STANDARD');
    assert.ok(content.schedules.seededSchedules.some(s => s.id === 'SCHED-24X7'), 'Must contain SCHED-24X7');
    assert.ok(Array.isArray(content.slaClocks?.clockStates), 'clockStates must be defined');
    assert.ok(content.slaClocks.clockStates.includes('RUNNING'), 'Must contain RUNNING');
    assert.ok(content.slaClocks.clockStates.includes('PAUSED'), 'Must contain PAUSED');
    assert.ok(content.slaClocks.clockStates.includes('COMPLETED'), 'Must contain COMPLETED');
    assert.ok(content.slaClocks.clockStates.includes('CANCELLED'), 'Must contain CANCELLED');
    assert.ok(content.endpoints.some(e => e.path === '/api/v1/support/business-hours/schedules'));
    assert.ok(content.endpoints.some(e => e.path === '/api/v1/support/sla/clocks/tickets/{ticketReference}'));
});

test('AC-02: Database Migration Verification (V258_1)', () => {
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V258_1__business_hours_holiday_calendars_and_sla_clocks.sql');
    assert.ok(fs.existsSync(migrationPath), 'V258_1 migration script must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_holiday_calendars'), 'Must create support_holiday_calendars');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_calendar_holidays'), 'Must create support_calendar_holidays');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_business_schedules'), 'Must create support_business_schedules');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_schedule_operating_periods'), 'Must create support_schedule_operating_periods');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_sla_clocks'), 'Must create support_ticket_sla_clocks');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_clock_transitions'), 'Must create support_sla_clock_transitions');
    assert.ok(sql.includes('SCHED-GLOBAL-STANDARD'), 'Must seed SCHED-GLOBAL-STANDARD');
    assert.ok(sql.includes('SCHED-24X7'), 'Must seed SCHED-24X7');
});

test('AC-03: Java Domain Models & DTOs for Business Hours', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'BusinessScheduleDto.java')), 'BusinessScheduleDto.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'OperatingPeriodDto.java')), 'OperatingPeriodDto.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'HolidayCalendarDto.java')), 'HolidayCalendarDto.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'HolidayEntryDto.java')), 'HolidayEntryDto.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ScheduleStatus.java')), 'ScheduleStatus.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'BusinessTimeCalculationRequest.java')), 'BusinessTimeCalculationRequest.java must exist');
    assert.ok(fs.existsSync(path.join(dtoDir, 'BusinessTimeCalculationResultDto.java')), 'BusinessTimeCalculationResultDto.java must exist');

    const periodSource = fs.readFileSync(path.join(dtoDir, 'OperatingPeriodDto.java'), 'utf8');
    assert.ok(periodSource.includes('startTime.isBefore(endTime)'), 'OperatingPeriodDto must enforce start < end');

    const scheduleSource = fs.readFileSync(path.join(dtoDir, 'BusinessScheduleDto.java'), 'utf8');
    assert.ok(scheduleSource.includes('Overlapping operating periods detected'), 'BusinessScheduleDto must detect overlapping operating periods');
});

test('AC-04: Business Time Calculation Service Implementation', () => {
    const serviceInterface = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/service/BusinessTimeCalculationService.java');
    const serviceImpl = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/service/impl/BusinessTimeCalculationServiceImpl.java');

    assert.ok(fs.existsSync(serviceInterface), 'BusinessTimeCalculationService.java must exist');
    assert.ok(fs.existsSync(serviceImpl), 'BusinessTimeCalculationServiceImpl.java must exist');

    const implCode = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implCode.includes('isBusinessTime'), 'Must implement isBusinessTime');
    assert.ok(implCode.includes('calculateBusinessMinutesBetween'), 'Must implement calculateBusinessMinutesBetween');
    assert.ok(implCode.includes('addBusinessMinutes'), 'Must implement addBusinessMinutes');
    assert.ok(implCode.includes('getNextBusinessTime'), 'Must implement getNextBusinessTime');
    assert.ok(implCode.includes('isHoliday'), 'Must check holiday calendar');
});

test('AC-05: SLA Clock Domain Models & DTOs', () => {
    const slaDtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/dto');
    assert.ok(fs.existsSync(path.join(slaDtoDir, 'TicketSlaClockDto.java')), 'TicketSlaClockDto.java must exist');
    assert.ok(fs.existsSync(path.join(slaDtoDir, 'SlaClockState.java')), 'SlaClockState.java must exist');
    assert.ok(fs.existsSync(path.join(slaDtoDir, 'SlaClockStatus.java')), 'SlaClockStatus.java must exist');
    assert.ok(fs.existsSync(path.join(slaDtoDir, 'ClockTransitionRequest.java')), 'ClockTransitionRequest.java must exist');
    assert.ok(fs.existsSync(path.join(slaDtoDir, 'SlaClockTransitionDto.java')), 'SlaClockTransitionDto.java must exist');

    const clockDtoCode = fs.readFileSync(path.join(slaDtoDir, 'TicketSlaClockDto.java'), 'utf8');
    assert.ok(clockDtoCode.includes('accumulatedBusinessMinutes'), 'TicketSlaClockDto must track accumulatedBusinessMinutes');
    assert.ok(clockDtoCode.includes('remainingMinutes'), 'TicketSlaClockDto must track remainingMinutes');
    assert.ok(clockDtoCode.includes('deadline'), 'TicketSlaClockDto must track deadline');
    assert.ok(clockDtoCode.includes('progressPercentage'), 'TicketSlaClockDto must track progressPercentage');
});

test('AC-06: SLA Clock Service Implementation', () => {
    const clockServiceInterface = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/service/TicketSlaClockService.java');
    const clockServiceImpl = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/service/impl/TicketSlaClockServiceImpl.java');

    assert.ok(fs.existsSync(clockServiceInterface), 'TicketSlaClockService.java must exist');
    assert.ok(fs.existsSync(clockServiceImpl), 'TicketSlaClockServiceImpl.java must exist');

    const clockCode = fs.readFileSync(clockServiceImpl, 'utf8');
    assert.ok(clockCode.includes('getTicketClocks'), 'Must implement getTicketClocks');
    assert.ok(clockCode.includes('initializeClocksForTicket'), 'Must implement initializeClocksForTicket');
    assert.ok(clockCode.includes('transitionClock'), 'Must implement transitionClock');
    assert.ok(clockCode.includes('handleTicketLifecycleEvent'), 'Must implement handleTicketLifecycleEvent');
    assert.ok(clockCode.includes('enrichClockMetrics'), 'Must dynamically calculate real-time metrics');
});

test('AC-07: Business Hours REST Controller API Endpoints', () => {
    const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/controller/BusinessHoursController.java');
    assert.ok(fs.existsSync(controllerPath), 'BusinessHoursController.java must exist');

    const code = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/business-hours")'), 'Must mount at /api/v1/support/business-hours');
    assert.ok(code.includes('@GetMapping("/schedules")'), 'Must define GET /schedules');
    assert.ok(code.includes('@PostMapping("/schedules")'), 'Must define POST /schedules');
    assert.ok(code.includes('@GetMapping("/calendars")'), 'Must define GET /calendars');
    assert.ok(code.includes('@PostMapping("/calculate/preview")'), 'Must define POST /calculate/preview');
});

test('AC-08: SLA Clock REST Controller API Endpoints', () => {
    const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaClockController.java');
    assert.ok(fs.existsSync(controllerPath), 'SlaClockController.java must exist');

    const code = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/sla/clocks")'), 'Must mount at /api/v1/support/sla/clocks');
    assert.ok(code.includes('@GetMapping("/tickets/{ticketReference}")'), 'Must define GET /tickets/{ticketReference}');
    assert.ok(code.includes('@PostMapping("/{clockId}/transition")'), 'Must define POST /{clockId}/transition');
    assert.ok(code.includes('@PostMapping("/initialize/{ticketReference}")'), 'Must define POST /initialize/{ticketReference}');
});

test('AC-09: Auditor Zero-Mutation Guard Invariant in SupportSecurityEvaluator', () => {
    const evalPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(evalPath, 'utf8');

    assert.ok(code.includes('canViewBusinessHours()'), 'Must implement canViewBusinessHours()');
    assert.ok(code.includes('canManageBusinessHours()'), 'Must implement canManageBusinessHours()');
    assert.ok(code.includes('canManageSlaClocks()'), 'Must implement canManageSlaClocks()');

    assert.ok(code.includes('Auditor zero-mutation guard: Auditor attempted business hours mutation'),
        'canManageBusinessHours must reject auditor mutations');
    assert.ok(code.includes('Auditor zero-mutation guard: Auditor attempted SLA clock mutation'),
        'canManageSlaClocks must reject auditor mutations');
});

test('Module 47 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["support-agent","support-team-lead","escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
