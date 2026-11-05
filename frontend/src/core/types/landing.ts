export interface FaqItem {
  question: string;
  answer: string;
}

export interface PricingPlan {
  id: string;
  name: string;
  badge?: string;
  monthlyPrice: number;
  annualPrice: number;
  description: string;
  features: string[];
  ctaLabel: string;
  popular?: boolean;
}

export interface SystemStatusData {
  service: string;
  status: 'UP' | 'DOWN' | 'DEGRADED';
  latencyMs: number;
  uptime: string;
  description: string;
}

export interface BlogPost {
  id: string;
  title: string;
  category: string;
  date: string;
  readTime: string;
  excerpt: string;
  author: string;
}

export interface JobOpening {
  id: string;
  title: string;
  department: string;
  location: string;
  type: string;
}

export interface GuideItem {
  id: string;
  title: string;
  category: string;
  summary: string;
  stepsCount: number;
}

