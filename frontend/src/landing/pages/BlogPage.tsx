import React from 'react';
import { Calendar, Clock, User, ArrowRight } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const BlogPage: React.FC = () => {
  const posts = [
    {
      id: '1',
      title: 'How We Scaled Our Distributed Microservices Backend to 50,000 Concurrent Requisitions',
      category: 'Engineering & Architecture',
      date: 'October 28, 2026',
      readTime: '6 min read',
      author: 'Platform Core Team',
      excerpt: 'Deep dive into our Java 21, Redis cache invalidation strategy, and database row-level multi-tenant isolation patterns.',
    },
    {
      id: '2',
      title: 'The Anatomy of a Perfect Technical Interview Scorecard',
      category: 'Hiring Playbooks',
      date: 'October 14, 2026',
      readTime: '4 min read',
      author: 'Elena Rostova, VP People',
      excerpt: 'Why unstructured whiteboard tests fail, and how structured objective rubrics reduce cognitive bias while boosting offer acceptance rates.',
    },
    {
      id: '3',
      title: 'Salary Negotiation in 2026: Benchmark Percentiles and Equity Valuation',
      category: 'Career Insights',
      date: 'September 30, 2026',
      readTime: '8 min read',
      author: 'Marcus Vance',
      excerpt: 'A comprehensive guide on evaluating pre-IPO stock options, RSU refresh grants, and base salary percentile metrics.',
    },
    {
      id: '4',
      title: 'Introducing hyrrapp 2.0: Automated Calendar Sync & Fraud Guard',
      category: 'Product Releases',
      date: 'September 15, 2026',
      readTime: '3 min read',
      author: 'Product Team',
      excerpt: 'Explore all the new capabilities launched in HirrApp 2.0, from instant Google Calendar collision prevention to ghost job detection.',
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '1000px' }}>
      <SectionHeader
        eyebrow="ENGINEERING & CAREER JOURNAL"
        title="Insights, updates, and hiring playbooks."
        subtitle="Read the latest articles from the HirrApp engineering, product, and talent acquisition teams."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '28px' }}>
        {posts.map((post) => (
          <article
            key={post.id}
            className="card"
            style={{
              padding: '32px',
              display: 'flex',
              flexDirection: 'column',
              borderRadius: 'var(--radius-xl, 24px)',
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '14px' }}>
              <span className="badge-pill" style={{ fontSize: '0.75rem' }}>{post.category}</span>
              <div style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                <Clock size={12} /> {post.readTime}
              </div>
            </div>

            <h3 style={{ fontSize: '1.25rem', fontWeight: 800, lineHeight: '1.4', marginBottom: '12px', color: 'var(--color-text-primary)' }}>
              {post.title}
            </h3>

            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', lineHeight: '1.6', marginBottom: '24px' }}>
              {post.excerpt}
            </p>

            <div style={{ marginTop: 'auto', borderTop: '1px solid var(--color-border)', paddingTop: '16px', display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.825rem', color: 'var(--color-text-muted)' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                <User size={14} /> {post.author}
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                <Calendar size={14} /> {post.date}
              </div>
            </div>
          </article>
        ))}
      </div>
    </main>
  );
};

