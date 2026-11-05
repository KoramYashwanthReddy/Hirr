import React, { useState } from 'react';
import { Mail, MessageSquare, Send, CheckCircle2, AlertCircle, Loader2 } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';
import { landingApi } from '../../core/api/client';

export const ContactPage: React.FC = () => {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [category, setCategory] = useState('General Inquiry');
  const [subject, setSubject] = useState('');
  const [message, setMessage] = useState('');

  const [loading, setLoading] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setLoading(true);

    try {
      await landingApi.submitContact({
        name,
        email,
        category,
        subject,
        message,
      });
      setSubmitted(true);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Failed to submit inquiry. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '800px' }}>
      <SectionHeader
        eyebrow="GET IN TOUCH"
        title="We'd love to hear from you."
        subtitle="Have questions about our enterprise plans, platform capabilities, or need assistance? Reach out to our engineering and support team."
      />

      {submitted ? (
        <div className="card" style={{ padding: '48px', textAlign: 'center' }}>
          <CheckCircle2 size={48} style={{ color: '#10B981', margin: '0 auto 16px auto' }} />
          <h3 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '8px' }}>Message Received</h3>
          <p style={{ color: 'var(--color-text-secondary)', fontSize: '1rem', marginBottom: '24px' }}>
            Thank you for contacting hyrrapp! A member of our team will review your message and reply to <strong>{email}</strong> within 1 business day.
          </p>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => {
              setSubmitted(false);
              setName('');
              setEmail('');
              setSubject('');
              setMessage('');
            }}
          >
            Send Another Message
          </button>
        </div>
      ) : (
        <div className="card" style={{ padding: '40px', borderRadius: 'var(--radius-xl, 24px)' }}>
          {errorMessage && (
            <div role="alert" style={{ background: '#FEF2F2', border: '1px solid #FCA5A5', color: '#DC2626', padding: '12px 16px', borderRadius: 'var(--radius-md, 10px)', marginBottom: '20px', display: 'flex', alignItems: 'center', gap: '8px' }}>
              <AlertCircle size={18} />
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px', marginBottom: '20px' }}>
              <div className="form-group">
                <label className="form-label" htmlFor="contact-name">Your Name</label>
                <input
                  id="contact-name"
                  type="text"
                  className="form-input"
                  placeholder="Jane Doe"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="contact-email">Email Address</label>
                <input
                  id="contact-email"
                  type="email"
                  className="form-input"
                  placeholder="jane.doe@company.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px', marginBottom: '20px' }}>
              <div className="form-group">
                <label className="form-label" htmlFor="contact-category">Inquiry Type</label>
                <select
                  id="contact-category"
                  className="form-input"
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                >
                  <option value="Enterprise Sales">Enterprise Sales & Demo</option>
                  <option value="Technical Support">Technical Platform Support</option>
                  <option value="Partnerships">Integration Partnerships</option>
                  <option value="Security & Compliance">Security & Compliance Inquiry</option>
                  <option value="General Inquiry">General Inquiry</option>
                </select>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="contact-subject">Subject</label>
                <input
                  id="contact-subject"
                  type="text"
                  className="form-input"
                  placeholder="How can we assist you?"
                  value={subject}
                  onChange={(e) => setSubject(e.target.value)}
                  required
                />
              </div>
            </div>

            <div className="form-group" style={{ marginBottom: '28px' }}>
              <label className="form-label" htmlFor="contact-message">Detailed Message</label>
              <textarea
                id="contact-message"
                className="form-input"
                rows={5}
                placeholder="Please describe your requirements, team size, or questions in detail..."
                value={message}
                onChange={(e) => setMessage(e.target.value)}
                required
              />
            </div>

            <button type="submit" className="btn btn-primary btn-lg" style={{ width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: '8px' }} disabled={loading}>
              {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : <>Send Message <Send size={18} /></>}
            </button>
          </form>
        </div>
      )}
    </main>
  );
};

