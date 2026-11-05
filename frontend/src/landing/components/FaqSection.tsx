import React, { useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';
import { FaqItem } from '../../core/types/landing';

export const defaultFaqItems: FaqItem[] = [
  {
    question: 'Is Hirr free for individual job seekers?',
    answer:
      'Yes! Individual job seekers get full access to 1-click Easy Apply, application status tracking, verified skill badges, and recruiter response SLA guarantees completely free with zero credit card required.',
  },
  {
    question: 'How does 1-click Easy Apply work with top MNCs?',
    answer:
      'Once your profile is set up, your verified work history, skill credentials, and customized resume versions are formatted to MNC standards. With one click, your application is delivered directly to hiring teams without filling out 20-page forms.',
  },
  {
    question: 'How do the Recruiter Response SLAs work?',
    answer:
      'Partner employers on Hirr commit to structured turnaround windows (typically 24 to 48 hours). When a hiring manager opens your resume, you receive an instant read receipt, and if an SLA window approaches without action, priority reminders are automatically sent.',
  },
  {
    question: 'How does Hirr verify salaries and job listings?',
    answer:
      'Every role on Hirr undergoes corporate domain authentication, ATS feed verification, and mandatory compensation disclosure. We automatically filter out fake postings, stale listings, and third-party recruitment spam.',
  },
  {
    question: 'What is the Verified Career Passport?',
    answer:
      'The Career Passport is your verified candidate identity. It validates your key technical competencies and previous work experience, allowing your application to bypass unverified applicant pools and jump straight into recruiter shortlists.',
  },
  {
    question: 'How does Hirr protect my personal data and resume documents?',
    answer:
      'All user documents and private application logs are encrypted with AES-256 at rest and TLS 1.3 in transit. We maintain strict tenant isolation and will never sell your personal information or resumes to third-party ad networks.',
  },
];

export const FaqSection: React.FC<{ items?: FaqItem[] }> = ({ items = defaultFaqItems }) => {
  const [openIndex, setOpenIndex] = useState<number | null>(0);

  const toggle = (idx: number) => {
    setOpenIndex(openIndex === idx ? null : idx);
  };

  return (
    <section className="faq-section" id="faq" style={{ padding: '80px 0' }}>
      <div className="container">
        <SectionHeader
          eyebrow="FREQUENTLY ASKED QUESTIONS"
          title="Got questions? We have answers."
          subtitle="Everything you need to know about navigating your job search with Hirr."
        />

        <div style={{ maxWidth: '820px', margin: '0 auto', display: 'flex', flexDirection: 'column', gap: '10px' }}>
          {items.map((item, idx) => {
            const isOpen = openIndex === idx;
            return (
              <div
                key={idx}
                className="faq-item"
                style={{
                  border: '1px solid #E5E7EB',
                  borderRadius: '10px',
                  background: '#FFFFFF',
                  overflow: 'hidden',
                  transition: 'all 0.15s ease',
                  boxShadow: '0 1px 3px rgba(0, 0, 0, 0.02)',
                }}
              >
                <button
                  type="button"
                  className="faq-question"
                  onClick={() => toggle(idx)}
                  aria-expanded={isOpen}
                  style={{
                    width: '100%',
                    padding: '18px 22px',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    background: 'none',
                    border: 'none',
                    cursor: 'pointer',
                    textAlign: 'left',
                    fontSize: '1rem',
                    fontWeight: 700,
                    color: '#0F172A',
                  }}
                >
                  <span>{item.question}</span>
                  <ChevronDown
                    size={18}
                    style={{
                      transform: isOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                      transition: 'transform 0.2s ease',
                      color: '#6B7280',
                      flexShrink: 0,
                      marginLeft: '12px',
                    }}
                  />
                </button>

                {isOpen && (
                  <div
                    className="faq-answer react-fade-in"
                    style={{
                      padding: '0 22px 18px 22px',
                      color: '#4B5563',
                      fontSize: '0.925rem',
                      lineHeight: '1.6',
                    }}
                  >
                    {item.answer}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};
