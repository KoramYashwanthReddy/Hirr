export const TEMPLATE_DATA = {
    'executive-modern': {
        name: 'Executive Modern',
        score: '99.4%',
        roleTitle: 'Staff Distributed Systems & Platform Architect',
        candidateName: 'Yashwanth R.',
        location: 'San Francisco, CA • US Citizen',
        phone: '+1 (415) 892-4190',
        email: 'yashwanth.r@example.com',
        links: ['linkedin.com/in/yashwanth-r', 'github.com/yashwanth-sys', 'yashwanth.dev'],
        summary: 'Staff Platform Architect with <strong>9+ years</strong> architecting fault-tolerant cloud-native distributed backends and high-throughput microservices. Proven engineering track record delivering <strong>99.999% uptime SLAs</strong> across multi-region infrastructure handling <strong>450k+ requests/sec</strong>. Deep expertise in event streaming topologies, gRPC contracts, Kubernetes platform orchestration, and cutting multi-million cloud egress footprints.',
        skills: [
            'Distributed Systems (Raft, Paxos)',
            'High-Throughput Go & Rust',
            'Kubernetes & Envoy Service Mesh',
            'Apache Kafka & Flink Streaming',
            'AWS / GCP Cloud Topologies',
            'gRPC, Protobuf & Wire Protocols',
            'Distributed Database Sharding',
            'OpenTelemetry & Chaos Engineering'
        ],
        experiences: [
            {
                title: 'Staff Distributed Systems Architect',
                date: '2022 – Present',
                company: 'Apex Cloud Platform Infrastructure',
                location: 'San Francisco, CA',
                bullets: [
                    'Architected next-generation global streaming mesh processing <strong>450k+ req/sec</strong> with p99 latency contained below 18ms across 4 AWS geographic regions.',
                    'Restructured inter-pod networking and serialized protobuf streaming, yielding <strong>$420,000 annual cloud bandwidth savings</strong>.',
                    'Mentored a core organization of 28 backend engineers, establishing cross-region disaster recovery protocols and automated chaos testing pipelines.'
                ]
            },
            {
                title: 'Senior Distributed Systems Engineer',
                date: '2019 – 2022',
                company: 'ScaleNet Global Networks',
                location: 'San Jose, CA',
                bullets: [
                    'Designed high-concurrency event ingestion platform handling 2.4 billion daily telemetry datapoints.',
                    'Optimized JVM garbage collection and Go runtime locks to reduce tail latency by 42%.'
                ]
            }
        ],
        atsBreakdown: {
            taleo: '99.8%',
            workday: '99.2%',
            greenhouse: '100%'
        },
        matchedSkills: ['Golang / Rust', 'Kubernetes', 'Distributed Systems', 'Microservices', 'Cloud Native'],
        benchmarkRole: 'Lead Distributed Systems Engineer'
    },
    'tech-minimalist': {
        name: 'Tech Minimalist',
        score: '98.9%',
        roleTitle: 'Principal Cloud & DevOps Architect',
        candidateName: 'Alex Morgan',
        location: 'Seattle, WA • US Citizen',
        phone: '+1 (206) 555-0149',
        email: 'alex.m@example.com',
        links: ['linkedin.com/in/alex-morgan', 'github.com/alex-infra', 'alexcloud.io'],
        summary: 'Cloud Architect with <strong>8+ years</strong> specializing in AWS infrastructure automation, Kubernetes cluster hardening, and GitOps pipelines. Reduced cloud expenditure by <strong>$650k annually</strong> while scaling containerized workloads to 800+ nodes.',
        skills: ['AWS Infrastructure', 'Terraform', 'Kubernetes & Helm', 'GitOps & ArgoCD', 'Python & Go', 'CI/CD Automation'],
        experiences: [
            {
                title: 'Principal Cloud Architect',
                date: '2021 – Present',
                company: 'CloudNexus Solutions',
                location: 'Seattle, WA',
                bullets: [
                    'Engineered multi-region EKS clusters serving 15M monthly active users with zero downtime deployments.',
                    'Implemented zero-trust network policies with Cilium eBPF, achieving SOC2 Type II security compliance.'
                ]
            }
        ],
        atsBreakdown: {
            taleo: '99.1%',
            workday: '98.5%',
            greenhouse: '99.5%'
        },
        matchedSkills: ['Terraform', 'Kubernetes', 'AWS', 'GitOps', 'Python/Go'],
        benchmarkRole: 'Cloud Architect & Infrastructure Lead'
    },
    'leadership-classic': {
        name: 'Leadership Classic',
        score: '99.1%',
        roleTitle: 'Vice President of Engineering',
        candidateName: 'Sarah Jenkins',
        location: 'New York, NY',
        phone: '+1 (212) 555-0198',
        email: 'sarah.j@example.com',
        links: ['linkedin.com/in/sarahjenkins-exec', 'sarahjenkins.executive'],
        summary: 'Executive Engineering Leader managing <strong>80+ engineers</strong> across 6 global product teams. Scaled annual recurring revenue from <strong>$12M to $85M</strong> while maintaining 94% engineering retention.',
        skills: ['Organizational Scaling', 'Technical Strategy', 'P&L Management', 'Executive Hiring', 'Agile Transformation'],
        experiences: [
            {
                title: 'Vice President of Engineering',
                date: '2020 – Present',
                company: 'Global Scale Enterprise Inc.',
                location: 'New York, NY',
                bullets: [
                    'Directed engineering strategy and multi-million dollar annual technology budget.',
                    'Re-architected core monolith into microservices, accelerating feature velocity by 300%.'
                ]
            }
        ],
        atsBreakdown: {
            taleo: '99.5%',
            workday: '99.0%',
            greenhouse: '98.8%'
        },
        matchedSkills: ['Engineering Leadership', 'P&L Management', 'Executive Strategy', 'Microservices', 'Team Scaling'],
        benchmarkRole: 'VP of Engineering / CTO'
    }
};
