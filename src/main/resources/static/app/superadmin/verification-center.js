/**
 * Super Admin — Verification Center Module
 * Enterprise SaaS UI/UX Implementation (Frontend-Only with Mock Data)
 */

(function() {
    'use strict';

    // ==========================================
    // 1. COMPREHENSIVE MOCK DATASET (14 CASES)
    // ==========================================
    const mockVerificationCases = [
        {
            id: 'HIRR-VER-2026-000184',
            companyName: 'Acme Technologies Inc.',
            legalName: 'Acme Technologies Incorporated',
            logoUrl: 'https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=100&auto=format&fit=crop&q=80',
            domain: 'acme.com',
            website: 'https://acme.com',
            companyType: 'PUBLIC_CORPORATION',
            industry: 'Enterprise Software & Cloud',
            country: 'United States',
            state: 'California',
            city: 'San Francisco',
            postalCode: '94105',
            registrationNumber: 'US-DEL-9847102',
            taxId: 'EIN-94-3829104',
            description: 'Leading provider of enterprise automation and AI-driven cloud solutions for Fortune 500 organizations.',
            
            ownerName: 'John Smith',
            ownerEmail: 'john.smith@acme.com',
            ownerPhone: '+1 (415) 892-1049',
            ownerRole: 'VP of Global Human Resources',

            currentStage: 'COMPANY_INFORMATION', // REGISTRATION, COMPANY_INFORMATION, BUSINESS_PROFILE, DOCUMENT_VERIFICATION, DOMAIN_VERIFICATION, FINAL_REVIEW
            status: 'UNDER_REVIEW', // PENDING_REVIEW, UNDER_REVIEW, CHANGES_REQUESTED, DOCUMENTS_REQUIRED, FINAL_REVIEW, APPROVED, REJECTED, ESCALATED
            priority: 'NORMAL', // LOW, NORMAL, HIGH, URGENT
            submittedDate: '2026-09-22 09:30 AM',
            lastUpdated: '2026-09-22 02:15 PM',
            reviewer: 'Sarah Jenkins',

            progress: 42,
            
            businessDetails: {
                structure: 'Parent Company / Enterprise',
                companySize: '1,000 - 5,000 employees',
                hiringVolume: '250+ hires / year',
                expectedRecruiters: 24,
                expectedHiringManagers: 60,
                expectedInterviewers: 120,
                hiringRegions: ['North America', 'Europe', 'Asia Pacific'],
                hiringModel: 'Hybrid & Remote',
                jobCategories: ['Software Engineering', 'Product Management', 'DevOps & Cloud', 'Data Science', 'Enterprise Sales']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'PENDING',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-001',
                    type: 'Certificate of Incorporation',
                    fileName: 'Acme_Inc_Certificate_of_Incorporation_2024.pdf',
                    fileSize: '2.4 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-22 09:35 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-002',
                    type: 'Tax Registration (W-9 / EIN Letter)',
                    fileName: 'IRS_EIN_Verification_Letter_Acme.pdf',
                    fileSize: '1.1 MB',
                    status: 'PENDING_REVIEW',
                    uploadedDate: '2026-09-22 09:36 AM',
                    version: 'v1.0',
                    reviewer: 'Unassigned',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-003',
                    type: 'Proof of Business Address',
                    fileName: 'San_Francisco_HQ_Lease_Agreement_2026.pdf',
                    fileSize: '4.8 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-22 09:40 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-004',
                    type: 'Company Logo',
                    fileName: 'acme_logo_brandmark_svg.png',
                    fileSize: '420 KB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-22 09:30 AM',
                    version: 'v1.0',
                    reviewer: 'System Auto-Check',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Match', status: 'PASS', details: 'john.smith@acme.com matches registered domain acme.com' },
                { key: 'Website Domain Check', label: 'DNS Verification', status: 'PASS', details: 'Active SSL certificate, DNS records verified' },
                { key: 'Duplicate Company Check', label: 'Deduplication Engine', status: 'PASS', details: 'No existing active workspaces for tax identifier' },
                { key: 'Registration Number', label: 'Government Registry', status: 'PASS', details: 'Delaware Division of Corporations entity active' },
                { key: 'Tax Identifier', label: 'IRS EIN Validation', status: 'PENDING', details: 'Pending cross-reference with IRS database' },
                { key: 'Document Integrity', label: 'SHA-256 Checksum', status: 'PASS', details: 'Checksum valid, no tamper marks detected' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 02:15 PM',
                    reviewer: 'Sarah Jenkins',
                    stage: 'Company Information',
                    decision: 'APPROVED',
                    reason: 'Legal company identity and Delaware registry records verified successfully.'
                },
                {
                    date: '22 Sep 2026 10:00 AM',
                    reviewer: 'System Automation Engine',
                    stage: 'Registration',
                    decision: 'APPROVED',
                    reason: 'Automated owner account verification email confirmed.'
                }
            ],

            auditTimeline: [
                { action: 'Reviewer Assigned', actor: 'Sarah Jenkins', date: '22 Sep 2026', time: '02:00 PM', category: 'ASSIGNMENT' },
                { action: 'Company Information Submitted', actor: 'John Smith', date: '22 Sep 2026', time: '09:40 AM', category: 'SUBMISSION' },
                { action: 'Registration Created', actor: 'John Smith', date: '22 Sep 2026', time: '09:30 AM', category: 'CREATION' }
            ],

            internalNotes: [
                {
                    author: 'Sarah Jenkins',
                    role: 'Compliance Lead',
                    timestamp: '22 Sep 2026 02:16 PM',
                    content: 'Delaware state filing matches exact legal name. Waiting on secondary tax document review.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000183',
            companyName: 'Apex Health Systems',
            legalName: 'Apex Health Solutions LLC',
            logoUrl: '',
            domain: 'apexhealth.org',
            website: 'https://apexhealth.org',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Healthcare & Biotechnology',
            country: 'United States',
            state: 'Massachusetts',
            city: 'Boston',
            postalCode: '02115',
            registrationNumber: 'US-MA-482910',
            taxId: 'EIN-04-9281740',
            description: 'Regional healthcare network specializing in specialized clinical research and patient portal technologies.',
            
            ownerName: 'Dr. Elena Rostova',
            ownerEmail: 'elena.rostova@apexhealth.org',
            ownerPhone: '+1 (617) 555-0192',
            ownerRole: 'Chief Medical Officer',

            currentStage: 'DOCUMENT_VERIFICATION',
            status: 'DOCUMENTS_REQUIRED',
            priority: 'HIGH',
            submittedDate: '2026-09-21 04:20 PM',
            lastUpdated: '2026-09-22 11:10 AM',
            reviewer: 'Marcus Vance',

            progress: 60,

            businessDetails: {
                structure: 'Independent Healthcare Network',
                companySize: '500 - 1,000 employees',
                hiringVolume: '100 - 250 hires / year',
                expectedRecruiters: 8,
                expectedHiringManagers: 25,
                expectedInterviewers: 50,
                hiringRegions: ['North America'],
                hiringModel: 'On-site & Hybrid',
                jobCategories: ['Clinical Research', 'Healthcare IT', 'Nursing & Medicine', 'Biostatistics']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'NEEDS_REVIEW',
                domainMatch: 'VERIFIED',
                address: 'NEEDS_REVIEW'
            },

            documents: [
                {
                    id: 'DOC-101',
                    type: 'Certificate of Incorporation',
                    fileName: 'Apex_Health_MA_LLC_Filing.pdf',
                    fileSize: '1.8 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-21 04:25 PM',
                    version: 'v1.0',
                    reviewer: 'Marcus Vance',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-102',
                    type: 'Proof of Business Address',
                    fileName: 'utility_bill_boston_office_scanned.jpg',
                    fileSize: '5.2 MB',
                    status: 'REJECTED',
                    uploadedDate: '2026-09-21 04:28 PM',
                    version: 'v1.0',
                    reviewer: 'Marcus Vance',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Match', status: 'PASS', details: 'Email domain apexhealth.org matches website' },
                { key: 'Website Domain Check', label: 'DNS Verification', status: 'PASS', details: 'Valid domain with SSL' },
                { key: 'Duplicate Company Check', label: 'Deduplication Engine', status: 'PASS', details: 'No duplicate records found' },
                { key: 'Registration Number', label: 'Government Registry', status: 'PASS', details: 'Massachusetts Secretary of State record valid' },
                { key: 'Tax Identifier', label: 'EIN Check', status: 'WARNING', details: 'Name discrepancy between W-9 and LLC registration' },
                { key: 'Document Verification', label: 'Address Document', status: 'FAIL', details: 'Utility bill is blurry and cut off at bottom margin' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 11:10 AM',
                    reviewer: 'Marcus Vance',
                    stage: 'Document Verification',
                    decision: 'CHANGES_REQUESTED',
                    reason: 'Proof of address scan is low quality and unreadable. Please provide a clear PDF utility bill.'
                }
            ],

            auditTimeline: [
                { action: 'Changes Requested', actor: 'Marcus Vance', date: '22 Sep 2026', time: '11:10 AM', category: 'DECISION' },
                { action: 'Documents Submitted', actor: 'Dr. Elena Rostova', date: '21 Sep 2026', time: '04:28 PM', category: 'SUBMISSION' }
            ],

            internalNotes: [
                {
                    author: 'Marcus Vance',
                    role: 'Senior Compliance Officer',
                    timestamp: '22 Sep 2026 11:12 AM',
                    content: 'Requested re-upload of address proof. Medical license cross-reference passed.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000182',
            companyName: 'Finovate Digital Solutions',
            legalName: 'Finovate India Private Limited',
            logoUrl: '',
            domain: 'finovate.in',
            website: 'https://finovate.in',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Fintech & Banking Technology',
            country: 'India',
            state: 'Karnataka',
            city: 'Bengaluru',
            postalCode: '560103',
            registrationNumber: 'U72200KA2021PTC149201',
            taxId: 'GSTIN-29AAACF1234A1Z5',
            description: 'Next-generation UPI payment gateway and digital lending API platform for micro-merchants.',
            
            ownerName: 'Rajesh Kumar',
            ownerEmail: 'rajesh@finovate.in',
            ownerPhone: '+91 98765 43210',
            ownerRole: 'Co-Founder & CEO',

            currentStage: 'FINAL_REVIEW',
            status: 'FINAL_REVIEW',
            priority: 'URGENT',
            submittedDate: '2026-09-20 11:00 AM',
            lastUpdated: '2026-09-22 04:00 PM',
            reviewer: 'Sarah Jenkins',

            progress: 90,

            businessDetails: {
                structure: 'Private Limited Enterprise',
                companySize: '250 - 500 employees',
                hiringVolume: '50 - 100 hires / year',
                expectedRecruiters: 5,
                expectedHiringManagers: 15,
                expectedInterviewers: 30,
                hiringRegions: ['India', 'Southeast Asia'],
                hiringModel: 'Hybrid',
                jobCategories: ['Backend Engineering (Java/Go)', 'Security Operations', 'Product Compliance', 'DevOps']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-201',
                    type: 'MCA Certificate of Incorporation',
                    fileName: 'Finovate_India_CoI_MCA_2021.pdf',
                    fileSize: '3.1 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-20 11:15 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-202',
                    type: 'GST Certificate',
                    fileName: 'GSTIN_29AAACF1234A1Z5_Certificate.pdf',
                    fileSize: '1.4 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-20 11:18 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Match', status: 'PASS', details: 'Primary email rajesh@finovate.in domain verified' },
                { key: 'Website Domain Check', label: 'DNS Check', status: 'PASS', details: 'Domain registered for 4+ years' },
                { key: 'Duplicate Company Check', label: 'Deduplication', status: 'PASS', details: 'CIN U72200KA2021PTC149201 unique' },
                { key: 'Registration Number', label: 'MCA Portal Sync', status: 'PASS', details: 'Ministry of Corporate Affairs filing active' },
                { key: 'Tax Identifier', label: 'GST Portal Sync', status: 'PASS', details: 'GSTIN active with clean compliance history' },
                { key: 'Document Verification', label: 'AI Document Parser', status: 'PASS', details: 'All official seals & QR codes validated' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 04:00 PM',
                    reviewer: 'Sarah Jenkins',
                    stage: 'Domain Verification',
                    decision: 'APPROVED',
                    reason: 'Domain WHOIS and corporate email authentication confirmed. Ready for workspace activation.'
                }
            ],

            auditTimeline: [
                { action: 'Moved to Final Review', actor: 'Sarah Jenkins', date: '22 Sep 2026', time: '04:00 PM', category: 'STAGE_ADVANCE' },
                { action: 'Domain Verification Approved', actor: 'Sarah Jenkins', date: '22 Sep 2026', time: '03:45 PM', category: 'DECISION' }
            ],

            internalNotes: [
                {
                    author: 'Sarah Jenkins',
                    role: 'Compliance Lead',
                    timestamp: '22 Sep 2026 04:05 PM',
                    content: 'High priority fast-track request for Finovate. All compliance signals 100% green.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000181',
            companyName: 'Nexus Global Logistics',
            legalName: 'Nexus Global Logistics UK Ltd',
            logoUrl: '',
            domain: 'nexus-logistics.co.uk',
            website: 'https://nexus-logistics.co.uk',
            companyType: 'PUBLIC_LIMITED',
            industry: 'Supply Chain & Freight Logistics',
            country: 'United Kingdom',
            state: 'Greater London',
            city: 'London',
            postalCode: 'EC2A 4NE',
            registrationNumber: 'UK-09482710',
            taxId: 'VAT-GB984201948',
            description: 'International freight forwarding, maritime transport management, and container tracking systems.',
            
            ownerName: 'Oliver Sterling',
            ownerEmail: 'oliver.sterling@gmail.com',
            ownerPhone: '+44 20 7946 0912',
            ownerRole: 'Global Managing Director',

            currentStage: 'BUSINESS_PROFILE',
            status: 'CHANGES_REQUESTED',
            priority: 'NORMAL',
            submittedDate: '2026-09-19 02:00 PM',
            lastUpdated: '2026-09-21 05:30 PM',
            reviewer: 'David Chen',

            progress: 33,

            businessDetails: {
                structure: 'Limited Commercial Entity',
                companySize: '100 - 250 employees',
                hiringVolume: '20 - 50 hires / year',
                expectedRecruiters: 3,
                expectedHiringManagers: 10,
                expectedInterviewers: 15,
                hiringRegions: ['United Kingdom', 'Europe'],
                hiringModel: 'On-site',
                jobCategories: ['Logistics Operations', 'Supply Chain Management', 'Warehouse Supervision']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'NEEDS_REVIEW',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-301',
                    type: 'Companies House Certificate',
                    fileName: 'UK_Companies_House_Certificate_Nexus.pdf',
                    fileSize: '1.9 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-19 02:10 PM',
                    version: 'v1.0',
                    reviewer: 'David Chen',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Mismatch Warning', status: 'WARNING', details: 'Owner registered with personal gmail.com instead of corporate nexus-logistics.co.uk email' },
                { key: 'Website Domain Check', label: 'DNS Verification', status: 'PASS', details: 'Website active' },
                { key: 'Duplicate Company Check', label: 'Deduplication', status: 'PASS', details: 'Unique record' },
                { key: 'Registration Number', label: 'Companies House Sync', status: 'PASS', details: 'Active UK corporate registration' }
            ],

            reviews: [
                {
                    date: '21 Sep 2026 05:30 PM',
                    reviewer: 'David Chen',
                    stage: 'Business Profile',
                    decision: 'CHANGES_REQUESTED',
                    reason: 'Registration submitted using personal Gmail address. Corporate domain email verification required.'
                }
            ],

            auditTimeline: [
                { action: 'Changes Requested', actor: 'David Chen', date: '21 Sep 2026', time: '05:30 PM', category: 'DECISION' }
            ],

            internalNotes: [
                {
                    author: 'David Chen',
                    role: 'Verification Analyst',
                    timestamp: '21 Sep 2026 05:32 PM',
                    content: 'Sent notification to applicant to verify via oliver.sterling@nexus-logistics.co.uk.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000180',
            companyName: 'Vanguard CyberSec',
            legalName: 'Vanguard Cyber Security Corp',
            logoUrl: '',
            domain: 'vanguardcyber.io',
            website: 'https://vanguardcyber.io',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Information Security & SOC',
            country: 'United States',
            state: 'Virginia',
            city: 'McLean',
            postalCode: '22102',
            registrationNumber: 'US-VA-9104821',
            taxId: 'EIN-54-9102834',
            description: 'Managed Detection & Response (MDR), threat intelligence, and FedRAMP compliance auditing.',
            
            ownerName: 'Samantha Vance',
            ownerEmail: 'svance@vanguardcyber.io',
            ownerPhone: '+1 (703) 555-0144',
            ownerRole: 'Director of Talent Acquisition',

            currentStage: 'FINAL_REVIEW',
            status: 'APPROVED',
            priority: 'NORMAL',
            submittedDate: '2026-09-18 10:00 AM',
            lastUpdated: '2026-09-22 09:00 AM',
            reviewer: 'Sarah Jenkins',

            progress: 100,

            businessDetails: {
                structure: 'Private Corporation',
                companySize: '250 - 500 employees',
                hiringVolume: '50 - 100 hires / year',
                expectedRecruiters: 6,
                expectedHiringManagers: 18,
                expectedInterviewers: 40,
                hiringRegions: ['North America'],
                hiringModel: 'Remote & Hybrid',
                jobCategories: ['Security Engineering', 'Penetration Testing', 'SOC Analysts', 'Compliance Officers']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-401',
                    type: 'Certificate of Incorporation',
                    fileName: 'VA_Corp_Certificate_Vanguard.pdf',
                    fileSize: '2.1 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-18 10:15 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                },
                {
                    id: 'DOC-402',
                    type: 'SOC2 Type II Audit Report Summary',
                    fileName: 'SOC2_TypeII_Attestation_2025.pdf',
                    fileSize: '4.5 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-18 10:20 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Verified corporate domain email' },
                { key: 'Website Domain Check', label: 'SSL & DNS', status: 'PASS', details: 'Validated DNS and TLS 1.3 cert' },
                { key: 'Duplicate Company Check', label: 'Deduplication', status: 'PASS', details: 'No duplicates' },
                { key: 'Registration Number', label: 'Virginia SCC Sync', status: 'PASS', details: 'Corporation in good standing' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 09:00 AM',
                    reviewer: 'Sarah Jenkins',
                    stage: 'Final Review',
                    decision: 'APPROVED',
                    reason: 'All 6 verification stages completed and validated. Company workspace activated.'
                }
            ],

            auditTimeline: [
                { action: 'Company Workspace Activated', actor: 'Sarah Jenkins', date: '22 Sep 2026', time: '09:00 AM', category: 'ACTIVATION' },
                { action: 'Final Review Approved', actor: 'Sarah Jenkins', date: '22 Sep 2026', time: '08:55 AM', category: 'DECISION' }
            ],

            internalNotes: [
                {
                    author: 'Sarah Jenkins',
                    role: 'Compliance Lead',
                    timestamp: '22 Sep 2026 09:01 AM',
                    content: 'Workspace activated. Sent onboarding confirmation email to svance@vanguardcyber.io.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000179',
            companyName: 'CryptoForge Labs',
            legalName: 'CryptoForge Technologies Pte Ltd',
            logoUrl: '',
            domain: 'cryptoforge-fake.biz',
            website: 'https://cryptoforge-fake.biz',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Blockchain & Cryptography',
            country: 'Other',
            state: 'Offshore',
            city: 'Panama City',
            postalCode: '00000',
            registrationNumber: 'INVALID-999-999',
            taxId: 'TAX-NONE-000',
            description: 'Unverified automated trading bot provider.',
            
            ownerName: 'Anonymous Admin',
            ownerEmail: 'admin@tempmail-service.net',
            ownerPhone: '+1 (000) 000-0000',
            ownerRole: 'Founder',

            currentStage: 'COMPANY_INFORMATION',
            status: 'REJECTED',
            priority: 'URGENT',
            submittedDate: '2026-09-17 08:10 PM',
            lastUpdated: '2026-09-18 10:00 AM',
            reviewer: 'Marcus Vance',

            progress: 15,

            businessDetails: {
                structure: 'Offshore Entity',
                companySize: '1 - 10 employees',
                hiringVolume: '1 - 5 hires / year',
                expectedRecruiters: 1,
                expectedHiringManagers: 1,
                expectedInterviewers: 1,
                hiringRegions: ['Global'],
                hiringModel: 'Remote',
                jobCategories: ['Crypto Marketing']
            },

            fieldStatus: {
                legalName: 'FAIL',
                registrationNumber: 'FAIL',
                taxId: 'FAIL',
                domainMatch: 'FAIL',
                address: 'FAIL'
            },

            documents: [],

            signals: [
                { key: 'Business Email Match', label: 'Disposable Email Check', status: 'FAIL', details: 'Blocked temporary email domain tempmail-service.net' },
                { key: 'Website Domain Check', label: 'Phishing Check', status: 'FAIL', details: 'Domain listed on threat intelligence blocklists' },
                { key: 'Registration Number', label: 'Registry Lookup', status: 'FAIL', details: 'Entity registration number does not exist' }
            ],

            reviews: [
                {
                    date: '18 Sep 2026 10:00 AM',
                    reviewer: 'Marcus Vance',
                    stage: 'Company Information',
                    decision: 'REJECTED',
                    reason: 'Failed security risk checks. Disposable email domain and fake incorporation details detected.'
                }
            ],

            auditTimeline: [
                { action: 'Verification Case Rejected', actor: 'Marcus Vance', date: '18 Sep 2026', time: '10:00 AM', category: 'DECISION' }
            ],

            internalNotes: [
                {
                    author: 'Marcus Vance',
                    role: 'Senior Compliance Officer',
                    timestamp: '18 Sep 2026 10:02 AM',
                    content: 'Blocked IP address range and flagged domain for platform abuse.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000178',
            companyName: 'Quantum AI Systems',
            legalName: 'Quantum Intelligence Solutions Inc',
            logoUrl: '',
            domain: 'quantumai.ca',
            website: 'https://quantumai.ca',
            companyType: 'PUBLIC_CORPORATION',
            industry: 'Artificial Intelligence & Robotics',
            country: 'Canada',
            state: 'Ontario',
            city: 'Toronto',
            postalCode: 'M5V 2T6',
            registrationNumber: 'CA-ON-4918201',
            taxId: 'BN-849102938RT0001',
            description: 'Quantum computing algorithms and deep neural network hardware accelerators.',
            
            ownerName: 'Dr. Marcus Vance',
            ownerEmail: 'm.vance@quantumai.ca',
            ownerPhone: '+1 (416) 555-0188',
            ownerRole: 'VP of Research',

            currentStage: 'DOMAIN_VERIFICATION',
            status: 'ESCALATED',
            priority: 'URGENT',
            submittedDate: '2026-09-16 03:30 PM',
            lastUpdated: '2026-09-22 01:00 PM',
            reviewer: 'Super Admin Security Lead',

            progress: 80,

            businessDetails: {
                structure: 'Public Tech Enterprise',
                companySize: '500 - 1,000 employees',
                hiringVolume: '100 - 250 hires / year',
                expectedRecruiters: 10,
                expectedHiringManagers: 30,
                expectedInterviewers: 70,
                hiringRegions: ['North America', 'Europe'],
                hiringModel: 'Hybrid',
                jobCategories: ['Quantum Physics Engineers', 'PyTorch / ML Researchers', 'Hardware Architects']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'NEEDS_REVIEW',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-501',
                    type: 'Corporations Canada Filing',
                    fileName: 'Federal_Corp_Canada_Quantum.pdf',
                    fileSize: '3.6 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-16 03:40 PM',
                    version: 'v1.0',
                    reviewer: 'David Chen',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Email domain quantumai.ca verified' },
                { key: 'Website Domain Check', label: 'Trademark Anomaly', status: 'WARNING', details: 'Domain name ownership transfer flagged in past 30 days' },
                { key: 'Duplicate Company Check', label: 'Deduplication', status: 'PASS', details: 'Unique tax BN' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 01:00 PM',
                    reviewer: 'David Chen',
                    stage: 'Domain Verification',
                    decision: 'ESCALATED',
                    reason: 'Recent WHOIS domain transfer requires manual executive security sign-off.'
                }
            ],

            auditTimeline: [
                { action: 'Case Escalated to Executive Security Lead', actor: 'David Chen', date: '22 Sep 2026', time: '01:00 PM', category: 'ESCALATION' }
            ],

            internalNotes: [
                {
                    author: 'David Chen',
                    role: 'Verification Analyst',
                    timestamp: '22 Sep 2026 01:01 PM',
                    content: 'Escalated due to recent domain acquisition sensitivity.'
                }
            ]
        },
        {
            id: 'HIRR-VER-2026-000177',
            companyName: 'CloudMatrix Networks',
            legalName: 'CloudMatrix Technologies LLC',
            logoUrl: '',
            domain: 'cloudmatrix.io',
            website: 'https://cloudmatrix.io',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Cloud Infrastructure & Kubernetes',
            country: 'United States',
            state: 'Texas',
            city: 'Austin',
            postalCode: '78701',
            registrationNumber: 'US-TX-8829104',
            taxId: 'EIN-74-8839201',
            description: 'Multi-cloud orchestration and observability infrastructure for microservices.',
            
            ownerName: 'Jessica Taylor',
            ownerEmail: 'jessica@cloudmatrix.io',
            ownerPhone: '+1 (512) 555-0199',
            ownerRole: 'Head of People Operations',

            currentStage: 'REGISTRATION',
            status: 'PENDING_REVIEW',
            priority: 'NORMAL',
            submittedDate: '2026-09-22 01:15 PM',
            lastUpdated: '2026-09-22 01:15 PM',
            reviewer: 'Unassigned',

            progress: 10,

            businessDetails: {
                structure: 'Private Startup',
                companySize: '50 - 100 employees',
                hiringVolume: '10 - 25 hires / year',
                expectedRecruiters: 2,
                expectedHiringManagers: 5,
                expectedInterviewers: 10,
                hiringRegions: ['North America'],
                hiringModel: 'Remote',
                jobCategories: ['Kubernetes Engineers', 'Go Developers', 'SREs']
            },

            fieldStatus: {
                legalName: 'PENDING',
                registrationNumber: 'PENDING',
                taxId: 'PENDING',
                domainMatch: 'VERIFIED',
                address: 'PENDING'
            },

            documents: [],

            signals: [
                { key: 'Business Email Match', label: 'Domain Match', status: 'PASS', details: 'Domain verified' },
                { key: 'Website Domain Check', label: 'DNS Verification', status: 'PASS', details: 'DNS valid' }
            ],

            reviews: [],

            auditTimeline: [
                { action: 'Registration Created', actor: 'Jessica Taylor', date: '22 Sep 2026', time: '01:15 PM', category: 'CREATION' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000176',
            companyName: 'Biolink Innovations',
            legalName: 'Biolink Pharmaceuticals GmbH',
            logoUrl: '',
            domain: 'biolink-pharma.de',
            website: 'https://biolink-pharma.de',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Pharmaceuticals & Life Sciences',
            country: 'Other',
            state: 'Bavaria',
            city: 'Munich',
            postalCode: '80331',
            registrationNumber: 'DE-HRB-984012',
            taxId: 'DE-984012948',
            description: 'Biopharmaceutical discovery platform focusing on mRNA targeted oncology vaccines.',
            
            ownerName: 'Dr. Hans Gruber',
            ownerEmail: 'h.gruber@biolink-pharma.de',
            ownerPhone: '+49 89 2018 3910',
            ownerRole: 'VP of Regulatory Affairs',

            currentStage: 'COMPANY_INFORMATION',
            status: 'PENDING_REVIEW',
            priority: 'LOW',
            submittedDate: '2026-09-22 02:40 PM',
            lastUpdated: '2026-09-22 02:40 PM',
            reviewer: 'Unassigned',

            progress: 25,

            businessDetails: {
                structure: 'German GmbH Corporation',
                companySize: '100 - 250 employees',
                hiringVolume: '20 - 50 hires / year',
                expectedRecruiters: 3,
                expectedHiringManagers: 8,
                expectedInterviewers: 15,
                hiringRegions: ['Europe'],
                hiringModel: 'On-site',
                jobCategories: ['Biochemists', 'Oncology Researchers', 'Lab Managers']
            },

            fieldStatus: {
                legalName: 'PENDING',
                registrationNumber: 'PENDING',
                taxId: 'PENDING',
                domainMatch: 'VERIFIED',
                address: 'PENDING'
            },

            documents: [
                {
                    id: 'DOC-601',
                    type: 'Handelsregister Extract (HRB)',
                    fileName: 'Munich_HRB_Extract_Biolink.pdf',
                    fileSize: '2.8 MB',
                    status: 'PENDING_REVIEW',
                    uploadedDate: '2026-09-22 02:45 PM',
                    version: 'v1.0',
                    reviewer: 'Unassigned',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'German corporate domain verified' },
                { key: 'Website Domain Check', label: 'SSL Check', status: 'PASS', details: 'Active SSL certificate' }
            ],

            reviews: [],

            auditTimeline: [
                { action: 'Company Information Submitted', actor: 'Dr. Hans Gruber', date: '22 Sep 2026', time: '02:40 PM', category: 'SUBMISSION' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000175',
            companyName: 'Solaris Renewable Energy',
            legalName: 'Solaris Energy Solutions Pty Ltd',
            logoUrl: '',
            domain: 'solarisenergy.com.au',
            website: 'https://solarisenergy.com.au',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Clean Energy & Utilities',
            country: 'Australia',
            state: 'New South Wales',
            city: 'Sydney',
            postalCode: '2000',
            registrationNumber: 'ACN-984-102-491',
            taxId: 'ABN-88-984-102-491',
            description: 'Commercial solar grid installation and utility-scale battery storage management.',
            
            ownerName: 'Liam Hemsworth',
            ownerEmail: 'liam@solarisenergy.com.au',
            ownerPhone: '+61 2 9281 4019',
            ownerRole: 'Chief Operating Officer',

            currentStage: 'BUSINESS_PROFILE',
            status: 'UNDER_REVIEW',
            priority: 'NORMAL',
            submittedDate: '2026-09-21 09:10 AM',
            lastUpdated: '2026-09-22 10:30 AM',
            reviewer: 'David Chen',

            progress: 50,

            businessDetails: {
                structure: 'Australian Proprietary Limited',
                companySize: '250 - 500 employees',
                hiringVolume: '50 - 100 hires / year',
                expectedRecruiters: 4,
                expectedHiringManagers: 12,
                expectedInterviewers: 25,
                hiringRegions: ['Australia'],
                hiringModel: 'Hybrid & On-site',
                jobCategories: ['Electrical Engineers', 'Project Managers', 'Solar Installers']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-701',
                    type: 'ASIC Certificate of Registration',
                    fileName: 'ASIC_ACN_984102491_Solaris.pdf',
                    fileSize: '1.7 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-21 09:15 AM',
                    version: 'v1.0',
                    reviewer: 'David Chen',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Primary email domain verified' },
                { key: 'Registration Number', label: 'ASIC Lookup', status: 'PASS', details: 'ASIC registry valid' }
            ],

            reviews: [
                {
                    date: '22 Sep 2026 10:30 AM',
                    reviewer: 'David Chen',
                    stage: 'Company Information',
                    decision: 'APPROVED',
                    reason: 'ASIC registration confirmed.'
                }
            ],

            auditTimeline: [
                { action: 'Company Information Approved', actor: 'David Chen', date: '22 Sep 2026', time: '10:30 AM', category: 'DECISION' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000174',
            companyName: 'Omni Retail Technologies',
            legalName: 'Omni Commerce Systems Inc',
            logoUrl: '',
            domain: 'omniratail.com',
            website: 'https://omniratail.com',
            companyType: 'PUBLIC_CORPORATION',
            industry: 'E-Commerce & Retail Tech',
            country: 'United States',
            state: 'New York',
            city: 'New York',
            postalCode: '10001',
            registrationNumber: 'US-NY-4920184',
            taxId: 'EIN-13-9841029',
            description: 'Omnichannel point-of-sale systems and inventory analytics for physical retail stores.',
            
            ownerName: 'Rachel Green',
            ownerEmail: 'rachel@omniratail.com',
            ownerPhone: '+1 (212) 555-0177',
            ownerRole: 'Director of HR',

            currentStage: 'DOCUMENT_VERIFICATION',
            status: 'DOCUMENTS_REQUIRED',
            priority: 'NORMAL',
            submittedDate: '2026-09-20 03:00 PM',
            lastUpdated: '2026-09-21 04:15 PM',
            reviewer: 'Sarah Jenkins',

            progress: 58,

            businessDetails: {
                structure: 'US Public Company',
                companySize: '500 - 1,000 employees',
                hiringVolume: '100 - 250 hires / year',
                expectedRecruiters: 7,
                expectedHiringManagers: 20,
                expectedInterviewers: 45,
                hiringRegions: ['North America'],
                hiringModel: 'Hybrid',
                jobCategories: ['Retail Engineers', 'POS Developers', 'Customer Success']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'NEEDS_REVIEW',
                domainMatch: 'VERIFIED',
                address: 'PENDING'
            },

            documents: [
                {
                    id: 'DOC-801',
                    type: 'Certificate of Incorporation',
                    fileName: 'NY_Incorporation_Omni.pdf',
                    fileSize: '2.5 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-20 03:10 PM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Email domain valid' }
            ],

            reviews: [
                {
                    date: '21 Sep 2026 04:15 PM',
                    reviewer: 'Sarah Jenkins',
                    stage: 'Document Verification',
                    decision: 'CHANGES_REQUESTED',
                    reason: 'Please upload tax W-9 form and physical NYC headquarters lease agreement.'
                }
            ],

            auditTimeline: [
                { action: 'Documents Requested', actor: 'Sarah Jenkins', date: '21 Sep 2026', time: '04:15 PM', category: 'DECISION' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000173',
            companyName: 'Starlight Media Studios',
            legalName: 'Starlight Entertainment LLC',
            logoUrl: '',
            domain: 'starlightmedia.co',
            website: 'https://starlightmedia.co',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Media & Digital Entertainment',
            country: 'United States',
            state: 'California',
            city: 'Los Angeles',
            postalCode: '90028',
            registrationNumber: 'US-CA-9841029',
            taxId: 'EIN-95-4819201',
            description: 'Digital animation studio, post-production VFX, and streaming content distribution.',
            
            ownerName: 'Carlos Rivera',
            ownerEmail: 'carlos@starlightmedia.co',
            ownerPhone: '+1 (323) 555-0122',
            ownerRole: 'Managing Producer',

            currentStage: 'FINAL_REVIEW',
            status: 'FINAL_REVIEW',
            priority: 'NORMAL',
            submittedDate: '2026-09-19 11:45 AM',
            lastUpdated: '2026-09-22 03:30 PM',
            reviewer: 'Marcus Vance',

            progress: 88,

            businessDetails: {
                structure: 'Private Production Studio',
                companySize: '100 - 250 employees',
                hiringVolume: '20 - 50 hires / year',
                expectedRecruiters: 2,
                expectedHiringManagers: 6,
                expectedInterviewers: 12,
                hiringRegions: ['North America'],
                hiringModel: 'On-site & Remote',
                jobCategories: ['VFX Artists', '3D Animators', 'Sound Engineers']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-901',
                    type: 'LLC Filing Certificate',
                    fileName: 'CA_LLC_Starlight_Media.pdf',
                    fileSize: '1.6 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-19 11:50 AM',
                    version: 'v1.0',
                    reviewer: 'Marcus Vance',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Domain verified' }
            ],

            reviews: [],

            auditTimeline: [
                { action: 'Moved to Final Review', actor: 'Marcus Vance', date: '22 Sep 2026', time: '03:30 PM', category: 'STAGE_ADVANCE' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000172',
            companyName: 'Hyperion Aerospace',
            legalName: 'Hyperion Defense & Aerospace Inc',
            logoUrl: '',
            domain: 'hyperion-aero.com',
            website: 'https://hyperion-aero.com',
            companyType: 'PUBLIC_CORPORATION',
            industry: 'Aerospace & Defense',
            country: 'United States',
            state: 'Washington',
            city: 'Seattle',
            postalCode: '98101',
            registrationNumber: 'US-WA-4810294',
            taxId: 'EIN-91-4820194',
            description: 'Autonomous drone navigation systems and satellite communication arrays.',
            
            ownerName: 'Gen. Arthur Pendelton',
            ownerEmail: 'a.pendelton@hyperion-aero.com',
            ownerPhone: '+1 (206) 555-0155',
            ownerRole: 'VP of Security Compliance',

            currentStage: 'FINAL_REVIEW',
            status: 'APPROVED',
            priority: 'HIGH',
            submittedDate: '2026-09-15 08:00 AM',
            lastUpdated: '2026-09-20 02:00 PM',
            reviewer: 'Sarah Jenkins',

            progress: 100,

            businessDetails: {
                structure: 'Defense Contractor',
                companySize: '1,000 - 5,000 employees',
                hiringVolume: '250+ hires / year',
                expectedRecruiters: 15,
                expectedHiringManagers: 40,
                expectedInterviewers: 90,
                hiringRegions: ['North America'],
                hiringModel: 'On-site Clearance Required',
                jobCategories: ['Avionics Engineers', 'Embedded C++ Developers', 'Clearance Officers']
            },

            fieldStatus: {
                legalName: 'VERIFIED',
                registrationNumber: 'VERIFIED',
                taxId: 'VERIFIED',
                domainMatch: 'VERIFIED',
                address: 'VERIFIED'
            },

            documents: [
                {
                    id: 'DOC-1001',
                    type: 'ITAR & SAM Registration',
                    fileName: 'SAM_Gov_Active_Vendor_Hyperion.pdf',
                    fileSize: '3.9 MB',
                    status: 'APPROVED',
                    uploadedDate: '2026-09-15 08:10 AM',
                    version: 'v1.0',
                    reviewer: 'Sarah Jenkins',
                    fileUrl: 'placeholder'
                }
            ],

            signals: [
                { key: 'Business Email Match', label: 'Domain Check', status: 'PASS', details: 'Domain verified' }
            ],

            reviews: [
                {
                    date: '20 Sep 2026 02:00 PM',
                    reviewer: 'Sarah Jenkins',
                    stage: 'Final Review',
                    decision: 'APPROVED',
                    reason: 'Defense contractor credentials and SAM.gov active clearance verified.'
                }
            ],

            auditTimeline: [
                { action: 'Company Workspace Activated', actor: 'Sarah Jenkins', date: '20 Sep 2026', time: '02:00 PM', category: 'ACTIVATION' }
            ],

            internalNotes: []
        },
        {
            id: 'HIRR-VER-2026-000171',
            companyName: 'Veritas Financial',
            legalName: 'Veritas Wealth Management Corp',
            logoUrl: '',
            domain: 'veritaswealth-unverified.net',
            website: 'https://veritaswealth-unverified.net',
            companyType: 'PRIVATE_LIMITED',
            industry: 'Wealth Management',
            country: 'United States',
            state: 'Florida',
            city: 'Miami',
            postalCode: '33131',
            registrationNumber: 'US-FL-000000',
            taxId: 'EIN-00-0000000',
            description: 'Unregulated offshore investment wealth desk.',
            
            ownerName: 'Victor Vance',
            ownerEmail: 'victor@veritaswealth-unverified.net',
            ownerPhone: '+1 (305) 555-0100',
            ownerRole: 'Managing Partner',

            currentStage: 'COMPANY_INFORMATION',
            status: 'REJECTED',
            priority: 'NORMAL',
            submittedDate: '2026-09-14 01:00 PM',
            lastUpdated: '2026-09-15 11:00 AM',
            reviewer: 'David Chen',

            progress: 20,

            businessDetails: {
                structure: 'Unregulated Fund Desk',
                companySize: '1 - 10 employees',
                hiringVolume: '1 - 5 hires / year',
                expectedRecruiters: 1,
                expectedHiringManagers: 1,
                expectedInterviewers: 1,
                hiringRegions: ['North America'],
                hiringModel: 'Remote',
                jobCategories: ['Investment Brokers']
            },

            fieldStatus: {
                legalName: 'FAIL',
                registrationNumber: 'FAIL',
                taxId: 'FAIL',
                domainMatch: 'FAIL',
                address: 'FAIL'
            },

            documents: [],

            signals: [
                { key: 'Registration Number', label: 'SEC & FINRA Lookup', status: 'FAIL', details: 'No SEC or FINRA registration found' }
            ],

            reviews: [
                {
                    date: '15 Sep 2026 11:00 AM',
                    reviewer: 'David Chen',
                    stage: 'Company Information',
                    decision: 'REJECTED',
                    reason: 'Failed FINRA/SEC broker registry requirements for financial advisory firm.'
                }
            ],

            auditTimeline: [
                { action: 'Verification Case Rejected', actor: 'David Chen', date: '15 Sep 2026', time: '11:00 AM', category: 'DECISION' }
            ],

            internalNotes: []
        }
    ];

    // ==========================================
    // 2. STATE MANAGEMENT OBJECT
    // ==========================================
    const state = {
        cases: JSON.parse(JSON.stringify(mockVerificationCases)),
        currentPage: 1,
        pageSize: 10,
        searchQuery: '',
        filters: {
            status: 'ALL',
            stage: 'ALL',
            priority: 'ALL',
            reviewer: 'ALL',
            country: 'ALL'
        },
        sortKey: 'NEWEST',
        activeSavedView: 'ALL',
        activeCaseId: null,
        activeTab: 'overview',
        
        activeModal: null,
        activeDocument: null
    };

    // Reviewer List for assignment modal
    const systemReviewers = [
        { name: 'Sarah Jenkins', email: 'sarah.jenkins@hyrrapp.com', role: 'Compliance Lead' },
        { name: 'Marcus Vance', email: 'marcus.vance@hyrrapp.com', role: 'Senior Verification Officer' },
        { name: 'David Chen', email: 'david.chen@hyrrapp.com', role: 'Verification Analyst' },
        { name: 'Unassigned', email: '', role: 'Unassigned Queue' }
    ];

    // Saved Views Presets
    const savedViewPresets = {
        'PENDING_MY': { status: 'PENDING_REVIEW', reviewer: 'ASSIGNED', name: 'My Pending Reviews' },
        'HIGH_PRIORITY': { priority: 'HIGH', name: 'High Priority' },
        'DOCS_PENDING': { status: 'DOCUMENTS_REQUIRED', name: 'Documents Pending' },
        'FINAL_REVIEW': { stage: 'FINAL_REVIEW', name: 'Final Review' }
    };

    // ==========================================
    // 3. CORE COMPUTED & FILTER FUNCTIONS
    // ==========================================
    function getFilteredCases() {
        return state.cases.filter(c => {
            if (state.searchQuery) {
                const q = state.searchQuery.toLowerCase().trim();
                const matchId = c.id.toLowerCase().includes(q);
                const matchComp = c.companyName.toLowerCase().includes(q) || c.legalName.toLowerCase().includes(q);
                const matchOwner = c.ownerName.toLowerCase().includes(q) || c.ownerEmail.toLowerCase().includes(q);
                const matchDomain = c.domain.toLowerCase().includes(q) || c.website.toLowerCase().includes(q);
                if (!matchId && !matchComp && !matchOwner && !matchDomain) return false;
            }

            if (state.filters.status !== 'ALL' && c.status !== state.filters.status) return false;
            if (state.filters.stage !== 'ALL' && c.currentStage !== state.filters.stage) return false;
            if (state.filters.priority !== 'ALL' && c.priority !== state.filters.priority) return false;
            
            if (state.filters.reviewer === 'UNASSIGNED' && c.reviewer !== 'Unassigned') return false;
            if (state.filters.reviewer === 'ASSIGNED' && c.reviewer === 'Unassigned') return false;

            if (state.filters.country !== 'ALL' && c.country !== state.filters.country) return false;

            return true;
        }).sort((a, b) => {
            if (state.sortKey === 'NEWEST') return b.id.localeCompare(a.id);
            if (state.sortKey === 'OLDEST') return a.id.localeCompare(b.id);
            if (state.sortKey === 'COMPANY_NAME') return a.companyName.localeCompare(b.companyName);
            if (state.sortKey === 'PRIORITY') {
                const pMap = { URGENT: 4, HIGH: 3, NORMAL: 2, LOW: 1 };
                return (pMap[b.priority] || 0) - (pMap[a.priority] || 0);
            }
            if (state.sortKey === 'STAGE') return a.currentStage.localeCompare(b.currentStage);
            return 0;
        });
    }

    function getPaginatedCases(filtered) {
        const start = (state.currentPage - 1) * state.pageSize;
        return filtered.slice(start, start + state.pageSize);
    }

    function computeStats() {
        const stats = {
            pending: 0, underReview: 0, changesRequested: 0, docsPending: 0,
            finalReview: 0, approved: 0, rejected: 0, escalated: 0
        };

        state.cases.forEach(c => {
            if (c.status === 'PENDING_REVIEW') stats.pending++;
            else if (c.status === 'UNDER_REVIEW') stats.underReview++;
            else if (c.status === 'CHANGES_REQUESTED') stats.changesRequested++;
            else if (c.status === 'DOCUMENTS_REQUIRED') stats.docsPending++;
            else if (c.status === 'FINAL_REVIEW') stats.finalReview++;
            else if (c.status === 'APPROVED') stats.approved++;
            else if (c.status === 'REJECTED') stats.rejected++;
            else if (c.status === 'ESCALATED') stats.escalated++;
        });

        return stats;
    }

    // ==========================================
    // 4. UI RENDER ENGINE
    // ==========================================
    function initVerificationCenter() {
        renderStatCards();
        renderTable();
        setupEventListeners();
    }

    function renderStatCards() {
        const container = document.getElementById('vc-stat-cards-container');
        if (!container) return;

        const stats = computeStats();

        const cardsConfig = [
            { label: 'Pending Review', value: stats.pending, sub: '+3 today', color: 'orange' },
            { label: 'Under Review', value: stats.underReview, sub: 'Active reviews', color: 'blue' },
            { label: 'Changes Requested', value: stats.changesRequested, sub: 'Awaiting applicant', color: 'amber' },
            { label: 'Documents Pending', value: stats.docsPending, sub: 'Awaiting upload', color: 'orange' },
            { label: 'Final Review', value: stats.finalReview, sub: 'Ready for decision', color: 'purple' },
            { label: 'Approved', value: stats.approved, sub: 'This month', color: 'green' },
            { label: 'Rejected', value: stats.rejected, sub: 'Compliance block', color: 'red' },
            { label: 'Escalated', value: stats.escalated, sub: 'Senior review', color: 'dark' }
        ];

        container.innerHTML = cardsConfig.map(card => `
            <div class="vc-stat-card vc-stat-${card.color}">
                <div class="vc-stat-top">
                    <span class="vc-stat-label">${card.label}</span>
                    <span class="vc-stat-badge ${card.color}">${card.value}</span>
                </div>
                <div class="vc-stat-value-row">
                    <span class="vc-stat-number">${card.value}</span>
                    <span class="vc-stat-subtext">${card.sub}</span>
                </div>
            </div>
        `).join('');
    }

    function renderTable() {
        const tbody = document.getElementById('vc-table-body');
        const paginationInfo = document.getElementById('vc-pagination-info');
        const paginationControls = document.getElementById('vc-pagination-controls');
        if (!tbody) return;

        const filtered = getFilteredCases();
        const paginated = getPaginatedCases(filtered);

        if (filtered.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9">
                        <div class="vc-empty-state">
                            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/><line x1="8" y1="11" x2="14" y2="11"/></svg>
                            <h3 class="vc-empty-title">No verification cases found</h3>
                            <p class="vc-empty-desc">Try adjusting your search keywords or clearing filters.</p>
                            <button class="sa-btn-secondary" id="btn-vc-reset-filters" style="margin-top: 12px;">Reset Filters</button>
                        </div>
                    </td>
                </tr>
            `;
            if (paginationInfo) paginationInfo.textContent = 'Showing 0 of 0 cases';
            if (paginationControls) paginationControls.innerHTML = '';
            return;
        }

        tbody.innerHTML = paginated.map(item => {
            const statusClass = getStatusClass(item.status);
            const stageLabel = getStageLabel(item.currentStage);
            const statusLabel = getStatusLabel(item.status);
            const priorityClass = getPriorityClass(item.priority);
            const logoSvg = item.logoUrl ? `<img src="${item.logoUrl}" class="vc-table-logo-img" alt="Logo">` : `<div class="vc-table-avatar-placeholder">${item.companyName.substring(0, 2).toUpperCase()}</div>`;

            return `
                <tr data-case-id="${item.id}" class="vc-table-row">
                    <td class="vc-td-id">
                        <a class="vc-case-id-link" data-action="view" data-id="${item.id}">${item.id}</a>
                    </td>
                    <td>
                        <div class="vc-company-cell">
                            ${logoSvg}
                            <div>
                                <div class="vc-company-name">${item.companyName}</div>
                                <div class="vc-company-domain">${item.domain}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="vc-owner-cell">
                            <div class="vc-owner-name">${item.ownerName}</div>
                            <div class="vc-owner-email">${item.ownerEmail}</div>
                        </div>
                    </td>
                    <td>
                        <span class="vc-stage-badge">${stageLabel}</span>
                    </td>
                    <td>
                        <span class="sa-status-badge-pill ${statusClass}">● ${statusLabel}</span>
                    </td>
                    <td>
                        <span class="vc-priority-badge ${priorityClass}">${item.priority}</span>
                    </td>
                    <td class="vc-td-date">${item.submittedDate}</td>
                    <td>
                        <span class="vc-reviewer-tag ${item.reviewer === 'Unassigned' ? 'unassigned' : ''}">${item.reviewer}</span>
                    </td>
                    <td class="vc-td-actions">
                        <button class="sa-btn-secondary sa-btn-sm btn-vc-view-case" data-action="view" data-id="${item.id}">View</button>
                    </td>
                </tr>
            `;
        }).join('');

        const total = filtered.length;
        const start = (state.currentPage - 1) * state.pageSize + 1;
        const end = Math.min(state.currentPage * state.pageSize, total);
        if (paginationInfo) {
            paginationInfo.textContent = `Showing ${start}–${end} of ${total} cases`;
        }

        if (paginationControls) {
            const totalPages = Math.ceil(total / state.pageSize);
            let pageBtns = '';
            for (let i = 1; i <= totalPages; i++) {
                pageBtns += `<button class="sa-page-btn ${i === state.currentPage ? 'active' : ''}" data-page="${i}">${i}</button>`;
            }

            paginationControls.innerHTML = `
                <button class="sa-page-btn" id="vc-page-prev" ${state.currentPage === 1 ? 'disabled' : ''}>Previous</button>
                <div style="display:inline-flex; gap:4px;">${pageBtns}</div>
                <button class="sa-page-btn" id="vc-page-next" ${state.currentPage === totalPages || totalPages === 0 ? 'disabled' : ''}>Next</button>
            `;
        }
    }

    function getStatusClass(status) {
        switch (status) {
            case 'APPROVED': return 'green';
            case 'UNDER_REVIEW': return 'blue';
            case 'FINAL_REVIEW': return 'purple';
            case 'CHANGES_REQUESTED': return 'orange';
            case 'DOCUMENTS_REQUIRED': return 'amber';
            case 'PENDING_REVIEW': return 'gray';
            case 'REJECTED': return 'red';
            case 'ESCALATED': return 'purple-dark';
            default: return 'gray';
        }
    }

    function getStatusLabel(status) {
        switch (status) {
            case 'PENDING_REVIEW': return 'Pending Review';
            case 'UNDER_REVIEW': return 'Under Review';
            case 'CHANGES_REQUESTED': return 'Changes Requested';
            case 'DOCUMENTS_REQUIRED': return 'Documents Pending';
            case 'FINAL_REVIEW': return 'Final Review';
            case 'APPROVED': return 'Approved';
            case 'REJECTED': return 'Rejected';
            case 'ESCALATED': return 'Escalated';
            default: return status;
        }
    }

    function getStageLabel(stage) {
        switch (stage) {
            case 'REGISTRATION': return 'Registration';
            case 'COMPANY_INFORMATION': return 'Company Info';
            case 'BUSINESS_PROFILE': return 'Business Profile';
            case 'DOCUMENT_VERIFICATION': return 'Documents';
            case 'DOMAIN_VERIFICATION': return 'Domain Check';
            case 'FINAL_REVIEW': return 'Final Review';
            default: return stage;
        }
    }

    function getPriorityClass(p) {
        switch (p) {
            case 'URGENT': return 'urgent';
            case 'HIGH': return 'high';
            case 'NORMAL': return 'normal';
            case 'LOW': return 'low';
            default: return 'normal';
        }
    }

    // ==========================================
    // 5. CASE DETAIL EXPERIENCE
    // ==========================================
    function openCaseDetail(caseId) {
        const item = state.cases.find(c => c.id === caseId);
        if (!item) return;

        state.activeCaseId = caseId;
        state.activeTab = 'overview';

        const listSection = document.getElementById('view-company-verifications');
        const detailSection = document.getElementById('view-company-verifications-detail');
        if (listSection && detailSection) {
            listSection.style.display = 'none';
            detailSection.style.display = 'block';
        }

        renderCaseDetailHeader(item);
        renderWorkflowStepper(item);
        renderDetailTabContent(item);
    }

    function closeCaseDetail() {
        state.activeCaseId = null;
        const listSection = document.getElementById('view-company-verifications');
        const detailSection = document.getElementById('view-company-verifications-detail');
        if (listSection && detailSection) {
            detailSection.style.display = 'none';
            listSection.style.display = 'block';
        }
        renderTable();
        renderStatCards();
    }

    function renderCaseDetailHeader(item) {
        const headerEl = document.getElementById('vc-detail-header-container');
        if (!headerEl) return;

        const statusClass = getStatusClass(item.status);
        const statusLabel = getStatusLabel(item.status);

        headerEl.innerHTML = `
            <div class="vc-detail-header-top">
                <button class="sa-btn-secondary" id="btn-vc-back-to-list" style="gap:6px;">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="15 18 9 12 15 6"/></svg>
                    Back to Verification Center
                </button>
                
                <div class="vc-detail-header-actions">
                    <button class="sa-btn-secondary" id="btn-detail-assign-reviewer">
                        Assign Reviewer
                    </button>
                    <button class="sa-btn-secondary" id="btn-detail-request-changes" style="color: #EA580C; border-color: #FED7AA; background: #FFF7ED;">
                        Request Changes
                    </button>
                    <button class="sa-btn-secondary" id="btn-detail-reject" style="color: #DC2626; border-color: #FECACA; background: #FEF2F2;">
                        Reject Case
                    </button>
                    <button class="sa-btn-primary" id="btn-detail-approve-stage" style="background: #16A34A; border-color: #16A34A;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        Approve Stage
                    </button>
                </div>
            </div>

            <div class="vc-detail-title-card">
                <div class="vc-detail-title-row">
                    <div class="vc-detail-main-info">
                        <span class="vc-detail-case-tag">${item.id}</span>
                        <h1 class="vc-detail-title">${item.companyName}</h1>
                        <a href="${item.website}" target="_blank" class="vc-detail-website-link">${item.domain} ↗</a>
                    </div>
                    <div class="vc-detail-status-stack">
                        <span class="sa-status-badge-pill ${statusClass}" style="font-size:0.875rem; padding:6px 14px;">● ${statusLabel}</span>
                        <span class="vc-priority-badge ${getPriorityClass(item.priority)}">${item.priority} Priority</span>
                    </div>
                </div>

                <div class="vc-detail-summary-grid">
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Current Stage</span>
                        <span class="vc-summary-value">${getStageLabel(item.currentStage)}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Submitted</span>
                        <span class="vc-summary-value">${item.submittedDate}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Assigned Reviewer</span>
                        <span class="vc-summary-value">${item.reviewer}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Progress</span>
                        <div class="vc-progress-bar-wrap">
                            <div class="vc-progress-bar-fill" style="width: ${item.progress}%;"></div>
                            <span class="vc-progress-text">${item.progress}%</span>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderWorkflowStepper(item) {
        const container = document.getElementById('vc-detail-stepper-container');
        if (!container) return;

        const stages = [
            { key: 'REGISTRATION', label: 'Registration' },
            { key: 'COMPANY_INFORMATION', label: 'Company Info' },
            { key: 'BUSINESS_PROFILE', label: 'Business Profile' },
            { key: 'DOCUMENT_VERIFICATION', label: 'Documents' },
            { key: 'DOMAIN_VERIFICATION', label: 'Domain Check' },
            { key: 'FINAL_REVIEW', label: 'Final Review' }
        ];

        const currentIndex = stages.findIndex(s => s.key === item.currentStage);

        container.innerHTML = `
            <div class="vc-stepper-card">
                <h4 class="vc-stepper-title">Verification Workflow Sequence</h4>
                <div class="vc-stepper-line-wrap">
                    ${stages.map((stage, idx) => {
                        let stepState = 'upcoming';
                        let iconHtml = `<span>${idx + 1}</span>`;

                        if (idx < currentIndex || item.status === 'APPROVED') {
                            stepState = 'completed';
                            iconHtml = '✓';
                        } else if (idx === currentIndex) {
                            stepState = 'current';
                            iconHtml = '●';
                        }

                        return `
                            <div class="vc-step-item ${stepState}">
                                <div class="vc-step-circle">${iconHtml}</div>
                                <span class="vc-step-label">${stage.label}</span>
                            </div>
                        `;
                    }).join('<div class="vc-step-divider"></div>')}
                </div>
            </div>
        `;
    }

    function renderDetailTabContent(item) {
        const tabsNav = document.getElementById('vc-detail-tabs-nav');
        const tabPane = document.getElementById('vc-detail-tab-pane');
        if (!tabsNav || !tabPane) return;

        const tabs = [
            { id: 'overview', label: 'Overview' },
            { id: 'company', label: 'Company Identity' },
            { id: 'business', label: 'Business Profile' },
            { id: 'documents', label: `Documents (${item.documents.length})` },
            { id: 'verification', label: 'Verification Signals' },
            { id: 'reviews', label: `Reviews (${item.reviews.length})` },
            { id: 'audit', label: 'Audit Timeline' }
        ];

        tabsNav.innerHTML = tabs.map(t => `
            <button class="vc-tab-btn ${t.id === state.activeTab ? 'active' : ''}" data-tab="${t.id}">${t.label}</button>
        `).join('');

        switch (state.activeTab) {
            case 'overview': tabPane.innerHTML = renderOverviewTab(item); break;
            case 'company': tabPane.innerHTML = renderCompanyTab(item); break;
            case 'business': tabPane.innerHTML = renderBusinessTab(item); break;
            case 'documents': tabPane.innerHTML = renderDocumentsTab(item); break;
            case 'verification': tabPane.innerHTML = renderVerificationTab(item); break;
            case 'reviews': tabPane.innerHTML = renderReviewsTab(item); break;
            case 'audit': tabPane.innerHTML = renderAuditTab(item); break;
            default: tabPane.innerHTML = renderOverviewTab(item);
        }
    }

    function renderOverviewTab(item) {
        const warnings = item.signals.filter(s => s.status === 'WARNING' || s.status === 'FAIL');

        return `
            <div class="vc-tab-grid-2">
                <div>
                    <div class="vc-card vc-card-alert" style="margin-bottom:16px;">
                        <div class="vc-alert-icon info">ℹ</div>
                        <div>
                            <h4 class="vc-card-title">Required Action</h4>
                            <p class="vc-card-desc">Current Stage <strong>${getStageLabel(item.currentStage)}</strong> requires admin compliance review and stage approval.</p>
                        </div>
                    </div>

                    ${warnings.length > 0 ? `
                        <div class="vc-card vc-card-alert warning" style="margin-bottom:16px;">
                            <div class="vc-alert-icon warning">⚠️</div>
                            <div>
                                <h4 class="vc-card-title">Compliance Warnings Identified (${warnings.length})</h4>
                                <ul style="margin-top:6px; padding-left:18px; font-size:0.8125rem; color:#9A3412;">
                                    ${warnings.map(w => `<li><strong>${w.key}:</strong> ${w.details}</li>`).join('')}
                                </ul>
                            </div>
                        </div>
                    ` : ''}

                    <div class="vc-card" style="margin-bottom:16px;">
                        <h3 class="vc-card-header-title">Executive Summary</h3>
                        <p style="font-size:0.875rem; color:#334155; line-height:1.5;">${item.description}</p>
                        <div style="margin-top:14px; display:grid; grid-template-columns: repeat(2, 1fr); gap:12px; font-size:0.8125rem;">
                            <div><span style="color:#64748B;">Company Type:</span> <strong>${item.companyType}</strong></div>
                            <div><span style="color:#64748B;">Industry:</span> <strong>${item.industry}</strong></div>
                            <div><span style="color:#64748B;">Country:</span> <strong>${item.country}</strong></div>
                            <div><span style="color:#64748B;">Tax ID:</span> <code>${item.taxId}</code></div>
                        </div>
                    </div>

                    <div class="vc-card">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:12px;">
                            <h3 class="vc-card-header-title">Internal Notes (${item.internalNotes.length})</h3>
                            <button class="sa-btn-secondary sa-btn-sm" id="btn-open-add-note">Add Note</button>
                        </div>
                        <div class="vc-notes-list">
                            ${item.internalNotes.length === 0 ? '<p style="font-size:0.8125rem; color:#94A3B8;">No internal notes added yet.</p>' : item.internalNotes.map(n => `
                                <div class="vc-note-item">
                                    <div class="vc-note-header">
                                        <strong>${n.author}</strong> <span class="vc-note-role">(${n.role})</span>
                                        <span class="vc-note-time">${n.timestamp}</span>
                                    </div>
                                    <div class="vc-note-body">${n.content}</div>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                </div>

                <div>
                    <div class="vc-card" style="margin-bottom:16px;">
                        <h3 class="vc-card-header-title">Applicant & Owner Profile</h3>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Full Name</span>
                            <span class="vc-info-val">${item.ownerName}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Email Address</span>
                            <span class="vc-info-val">${item.ownerEmail}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Phone</span>
                            <span class="vc-info-val">${item.ownerPhone}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Role Title</span>
                            <span class="vc-info-val">${item.ownerRole}</span>
                        </div>
                    </div>

                    <div class="vc-card">
                        <h3 class="vc-card-header-title">Verification Signals Snapshot</h3>
                        <div class="vc-signals-mini-list">
                            ${item.signals.map(s => `
                                <div class="vc-signal-mini-item">
                                    <span>${s.key}</span>
                                    <span class="vc-signal-badge ${s.status.toLowerCase()}">${s.status}</span>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderCompanyTab(item) {
        return `
            <div class="vc-tab-grid-2">
                <div class="vc-card">
                    <h3 class="vc-card-header-title">LEGAL IDENTITY</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Legal Company Name</span>
                        <span class="vc-info-val">${item.legalName} <span class="vc-field-tag verified">Verified</span></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Display Name</span>
                        <span class="vc-info-val">${item.companyName}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Company Type</span>
                        <span class="vc-info-val">${item.companyType}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Industry Sector</span>
                        <span class="vc-info-val">${item.industry}</span>
                    </div>

                    <h3 class="vc-card-header-title" style="margin-top:24px;">REGISTRATION & TAX</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Registration Number</span>
                        <span class="vc-info-val"><code>${item.registrationNumber}</code> <span class="vc-field-tag verified">Verified</span></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Tax Identifier / EIN</span>
                        <span class="vc-info-val"><code>${item.taxId}</code></span>
                    </div>
                </div>

                <div class="vc-card">
                    <h3 class="vc-card-header-title">BUSINESS PRESENCE</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Website Domain</span>
                        <span class="vc-info-val"><a href="${item.website}" target="_blank">${item.domain}</a></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Country</span>
                        <span class="vc-info-val">${item.country}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">State / Province</span>
                        <span class="vc-info-val">${item.state}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">City</span>
                        <span class="vc-info-val">${item.city}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Postal Code</span>
                        <span class="vc-info-val">${item.postalCode}</span>
                    </div>
                </div>
            </div>
        `;
    }

    function renderBusinessTab(item) {
        const d = item.businessDetails;
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">HIRING & HIRING STRUCTURE PROFILE</h3>
                <div class="vc-tab-grid-2">
                    <div>
                        <div class="vc-info-row"><span class="vc-info-label">Structure</span><span class="vc-info-val">${d.structure}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Size</span><span class="vc-info-val">${d.companySize}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Volume</span><span class="vc-info-val">${d.hiringVolume}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Model</span><span class="vc-info-val">${d.hiringModel}</span></div>
                    </div>
                    <div>
                        <div class="vc-info-row"><span class="vc-info-label">Expected Recruiters</span><span class="vc-info-val">${d.expectedRecruiters}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Managers</span><span class="vc-info-val">${d.expectedHiringManagers}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Interviewers</span><span class="vc-info-val">${d.expectedInterviewers}</span></div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderDocumentsTab(item) {
        if (item.documents.length === 0) {
            return `<div class="vc-card"><div class="vc-empty-state"><h3 class="vc-empty-title">No documents submitted</h3></div></div>`;
        }

        return `
            <div class="vc-card">
                <div class="sa-table-wrapper">
                    <table class="sa-table">
                        <thead>
                            <tr>
                                <th>DOCUMENT TYPE</th>
                                <th>FILE NAME</th>
                                <th>STATUS</th>
                                <th>UPLOADED DATE</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${item.documents.map(doc => `
                                <tr>
                                    <td><strong>${doc.type}</strong></td>
                                    <td>📄 ${doc.fileName} (${doc.fileSize})</td>
                                    <td><span class="sa-status-badge-pill ${getStatusClass(doc.status)}">● ${getStatusLabel(doc.status)}</span></td>
                                    <td>${doc.uploadedDate}</td>
                                    <td><button class="sa-btn-secondary sa-btn-sm btn-vc-preview-doc" data-doc-id="${doc.id}">View</button></td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            </div>
        `;
    }

    function renderVerificationTab(item) {
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">SYSTEM COMPLIANCE SIGNALS & CHECKS</h3>
                <div class="vc-signals-grid">
                    ${item.signals.map(s => `
                        <div class="vc-signal-card ${s.status.toLowerCase()}">
                            <div class="vc-signal-header">
                                <span class="vc-signal-title">${s.key}</span>
                                <span class="vc-signal-badge ${s.status.toLowerCase()}">${s.status}</span>
                            </div>
                            <div class="vc-signal-desc">${s.details}</div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    function renderReviewsTab(item) {
        return `
            <div class="vc-card">
                <div class="vc-reviews-timeline">
                    ${item.reviews.map(r => `
                        <div class="vc-review-item">
                            <div class="vc-review-header">
                                <strong>${r.reviewer}</strong> reviewed <span>${r.stage}</span>
                                <span class="sa-status-badge-pill ${getStatusClass(r.decision)}">● ${r.decision}</span>
                            </div>
                            <div class="vc-review-date">${r.date}</div>
                            <div class="vc-review-reason">"${r.reason}"</div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    function renderAuditTab(item) {
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">CASE AUDIT TRAIL</h3>
                <div class="vc-audit-timeline">
                    ${item.auditTimeline.map(a => `
                        <div class="vc-audit-node">
                            <div class="vc-audit-content">
                                <div class="vc-audit-action">${a.action}</div>
                                <div class="vc-audit-meta">By <strong>${a.actor}</strong> on ${a.date} ${a.time}</div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    // ==========================================
    // 6. MODAL HANDLERS
    // ==========================================
    function openModal(modalId) {
        const backdrop = document.getElementById('vc-modal-backdrop');
        const modal = document.getElementById(modalId);
        if (backdrop && modal) {
            backdrop.style.display = 'flex';
            document.querySelectorAll('.vc-modal').forEach(m => m.style.display = 'none');
            modal.style.display = 'block';
        }
    }

    function closeModal() {
        const backdrop = document.getElementById('vc-modal-backdrop');
        if (backdrop) backdrop.style.display = 'none';
        document.querySelectorAll('.vc-modal').forEach(m => m.style.display = 'none');
    }

    function handleApproveStage() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        const sequence = ['REGISTRATION', 'COMPANY_INFORMATION', 'BUSINESS_PROFILE', 'DOCUMENT_VERIFICATION', 'DOMAIN_VERIFICATION', 'FINAL_REVIEW'];
        const currentIdx = sequence.findIndex(s => s === activeCase.currentStage);

        if (currentIdx < sequence.length - 1) {
            activeCase.currentStage = sequence[currentIdx + 1];
            activeCase.status = 'UNDER_REVIEW';
            activeCase.progress = Math.min(100, activeCase.progress + 15);
        } else {
            activeCase.status = 'APPROVED';
            activeCase.progress = 100;
        }

        activeCase.lastUpdated = new Date().toLocaleString();
        activeCase.reviews.unshift({
            date: new Date().toLocaleString(),
            reviewer: 'Super Admin',
            stage: getStageLabel(sequence[currentIdx]),
            decision: 'APPROVED',
            reason: 'Stage approved.'
        });

        closeModal();
        if (window.showToast) window.showToast(`Stage approved. Advanced to ${getStageLabel(activeCase.currentStage)}.`, 'success');
        openCaseDetail(activeCase.id);
    }

    function handleRequestChanges() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.status = 'CHANGES_REQUESTED';
        activeCase.lastUpdated = new Date().toLocaleString();
        activeCase.reviews.unshift({
            date: new Date().toLocaleString(),
            reviewer: 'Super Admin',
            stage: getStageLabel(activeCase.currentStage),
            decision: 'CHANGES_REQUESTED',
            reason: 'Additional documents required.'
        });

        closeModal();
        if (window.showToast) window.showToast('Requested changes sent to applicant.', 'info');
        openCaseDetail(activeCase.id);
    }

    function handleRejectCase() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.status = 'REJECTED';
        activeCase.lastUpdated = new Date().toLocaleString();

        closeModal();
        if (window.showToast) window.showToast('Case rejected.', 'error');
        openCaseDetail(activeCase.id);
    }

    function handleAssignReviewer() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.reviewer = 'Sarah Jenkins';
        closeModal();
        if (window.showToast) window.showToast('Reviewer assigned to Sarah Jenkins.', 'success');
        openCaseDetail(activeCase.id);
    }

    // ==========================================
    // 7. EVENT LISTENERS
    // ==========================================
    function setupEventListeners() {
        const searchInput = document.getElementById('vc-search-input');
        if (searchInput) {
            searchInput.addEventListener('input', (e) => {
                state.searchQuery = e.target.value;
                state.currentPage = 1;
                renderTable();
            });
        }

        const sortSelect = document.getElementById('vc-sort-select');
        if (sortSelect) {
            sortSelect.addEventListener('change', (e) => {
                state.sortKey = e.target.value;
                renderTable();
            });
        }

        document.addEventListener('click', (e) => {
            const viewTarget = e.target.closest('[data-action="view"]');
            if (viewTarget) {
                openCaseDetail(viewTarget.getAttribute('data-id'));
                return;
            }

            if (e.target.closest('#btn-vc-back-to-list')) {
                closeCaseDetail();
                return;
            }

            const tabBtn = e.target.closest('.vc-tab-btn');
            if (tabBtn) {
                state.activeTab = tabBtn.getAttribute('data-tab');
                const activeCase = state.cases.find(c => c.id === state.activeCaseId);
                if (activeCase) renderDetailTabContent(activeCase);
                return;
            }

            if (e.target.closest('#btn-detail-approve-stage')) openModal('modal-vc-approve-stage');
            if (e.target.closest('#btn-detail-request-changes')) openModal('modal-vc-request-changes');
            if (e.target.closest('#btn-detail-reject')) openModal('modal-vc-reject-case');
            if (e.target.closest('#btn-detail-assign-reviewer')) openModal('modal-vc-assign-reviewer');

            if (e.target.closest('.vc-modal-close') || e.target.closest('.btn-vc-modal-cancel')) {
                closeModal();
            }

            if (e.target.closest('#btn-submit-approve-stage')) handleApproveStage();
            if (e.target.closest('#btn-submit-request-changes')) handleRequestChanges();
            if (e.target.closest('#btn-submit-reject-case')) handleRejectCase();
            if (e.target.closest('#btn-submit-assign-reviewer')) handleAssignReviewer();
        });
    }

    window.initVerificationCenter = initVerificationCenter;

})();
