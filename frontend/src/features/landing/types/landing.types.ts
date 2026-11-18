export interface NavItem {
  label: string;
  href: string;
  isRoute?: boolean;
}

export interface HeroStatItem {
  value: string;
  label: string;
  subtext: string;
  accentSubtext?: boolean;
}

export interface TransparencyPillarItem {
  number: string;
  category: string;
  title: string;
  description: string;
  footerMetric: string;
}

export interface FeatureBulletItem {
  title: string;
  description: string;
}

export interface FeatureSectionContent {
  id: string;
  stepNumber: string;
  eyebrowLabel: string;
  title: string;
  description: string;
  bullets: FeatureBulletItem[];
  visualPosition: 'left' | 'right';
}

export interface AccountabilityStageItem {
  step: string;
  title: string;
  badgeText: string;
  badgeTone: 'success' | 'accent' | 'neutral';
  description: string;
  highlighted?: boolean;
}

export interface ScreeningMatrixItem {
  index: string;
  title: string;
  badgeText: string;
  badgeTone: 'success' | 'accent' | 'primary';
  description: string;
  progressPercent: number;
}

export interface InterviewRoundItem {
  code: string;
  title: string;
  badgeText: string;
  badgeTone: 'success' | 'accent' | 'neutral';
  description: string;
  tags?: string[];
  rubricTitle?: string;
  rubricDescription?: string;
  highlighted?: boolean;
}

export interface FooterLinkItem {
  label: string;
  href: string;
  isRoute?: boolean;
}

export interface FooterColumn {
  heading: string;
  links: FooterLinkItem[];
}

export interface LandingActionProps {
  onOpenRegister?: () => void;
  onOpenLogin?: () => void;
}

export interface LegalSectionItem {
  id: string;
  title: string;
  badge?: string;
  summary?: string;
  content: string[];
  subsections?: {
    title: string;
    paragraphs: string[];
    listItems?: string[];
  }[];
  regulatoryReferences?: string[];
}

export interface LegalDocumentData {
  documentType: 'privacy' | 'terms';
  title: string;
  eyebrow: string;
  lastUpdated: string;
  effectiveDate: string;
  jurisdictionSummary: string[];
  governanceHighlights: {
    label: string;
    description: string;
  }[];
  corporateTiersCoverage?: {
    tier: string;
    badge: string;
    description: string;
    keyCommitments: string[];
  }[];
  sections: LegalSectionItem[];
  contactDesk: {
    title: string;
    role: string;
    email: string;
    address: string;
    dpoNotice?: string;
  };
}

