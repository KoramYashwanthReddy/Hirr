import React, { useState } from 'react';
import {
  Send,
  CheckCircle2,
  AlertCircle,
  Loader2,
  ChevronDown,
  User,
  AtSign,
  HelpCircle,
  FileText,
} from 'lucide-react';
import { SectionHeader } from '../components/SectionHeader';
import { landingApi } from '../api/landing.api';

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
    <main id="main-content" className="w-full bg-canvas py-14 sm:py-20">
      <div className="mx-auto max-w-3xl px-4 sm:px-6">
        <SectionHeader
          eyebrow="GET IN TOUCH"
          title="We'd love to hear from you."
          subtitle="Have questions about our enterprise plans, platform capabilities, or need assistance? Reach out to our engineering and support team."
        />

        {submitted ? (
          <div className="rounded-2xl border border-border-default bg-surface p-8 text-center shadow-sm sm:p-12">
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 dark:bg-emerald-950/40 dark:text-emerald-400">
              <CheckCircle2 className="h-8 w-8" />
            </div>
            <h3 className="mb-2 font-display text-2xl font-bold tracking-tight text-ink-primary">
              Message Received
            </h3>
            <p className="mx-auto mb-6 max-w-md text-sm leading-relaxed text-ink-secondary">
              Thank you for contacting Hirr! A member of our team will review your message and reply to{' '}
              <strong className="text-ink-primary">{email}</strong> within 1 business day.
            </p>
            <button
              type="button"
              onClick={() => {
                setSubmitted(false);
                setName('');
                setEmail('');
                setSubject('');
                setMessage('');
              }}
              className="inline-flex items-center justify-center gap-2 rounded-xl border border-border-default bg-surface px-5 py-2.5 text-sm font-semibold text-ink-primary shadow-xs transition-all duration-200 hover:border-border-hover hover:bg-subtle active:scale-[0.98] cursor-pointer"
            >
              Send Another Message
            </button>
          </div>
        ) : (
          <div className="rounded-2xl border border-border-default bg-surface p-6 shadow-sm transition-all sm:p-10">
            {errorMessage && (
              <div
                role="alert"
                className="mb-6 flex items-start gap-3 rounded-xl border border-red-200 bg-red-50/90 p-4 text-xs text-red-700 sm:text-sm dark:border-red-900/50 dark:bg-red-950/30 dark:text-red-400"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600 dark:text-red-400" />
                <span className="flex-1 font-medium">{errorMessage}</span>
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-6">
              <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="contact-name"
                    className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-secondary"
                  >
                    Your Name <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <input
                      id="contact-name"
                      type="text"
                      className="w-full rounded-xl border border-border-default bg-canvas py-3 pr-4 pl-10 text-sm text-ink-primary placeholder:text-ink-muted transition-all duration-200 hover:border-border-hover focus:border-tier-pro focus:bg-surface focus:outline-none focus:ring-4 focus:ring-tier-pro/10"
                      placeholder="Jane Doe"
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      required
                    />
                    <User className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  </div>
                </div>

                <div>
                  <label
                    htmlFor="contact-email"
                    className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-secondary"
                  >
                    Email Address <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <input
                      id="contact-email"
                      type="email"
                      className="w-full rounded-xl border border-border-default bg-canvas py-3 pr-4 pl-10 text-sm text-ink-primary placeholder:text-ink-muted transition-all duration-200 hover:border-border-hover focus:border-tier-pro focus:bg-surface focus:outline-none focus:ring-4 focus:ring-tier-pro/10"
                      placeholder="jane.doe@company.com"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      required
                    />
                    <AtSign className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  </div>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="contact-category"
                    className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-secondary"
                  >
                    Inquiry Type <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <select
                      id="contact-category"
                      className="w-full appearance-none rounded-xl border border-border-default bg-canvas py-3 pr-10 pl-10 text-sm text-ink-primary transition-all duration-200 hover:border-border-hover focus:border-tier-pro focus:bg-surface focus:outline-none focus:ring-4 focus:ring-tier-pro/10 cursor-pointer"
                      value={category}
                      onChange={(e) => setCategory(e.target.value)}
                    >
                      <option value="Enterprise Sales">Enterprise Sales & Demo</option>
                      <option value="Technical Support">Technical Platform Support</option>
                      <option value="Partnerships">Integration Partnerships</option>
                      <option value="Security & Compliance">Security & Compliance Inquiry</option>
                      <option value="General Inquiry">General Inquiry</option>
                    </select>
                    <HelpCircle className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                    <ChevronDown className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  </div>
                </div>

                <div>
                  <label
                    htmlFor="contact-subject"
                    className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-secondary"
                  >
                    Subject <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <input
                      id="contact-subject"
                      type="text"
                      className="w-full rounded-xl border border-border-default bg-canvas py-3 pr-4 pl-10 text-sm text-ink-primary placeholder:text-ink-muted transition-all duration-200 hover:border-border-hover focus:border-tier-pro focus:bg-surface focus:outline-none focus:ring-4 focus:ring-tier-pro/10"
                      placeholder="How can we assist you?"
                      value={subject}
                      onChange={(e) => setSubject(e.target.value)}
                      required
                    />
                    <FileText className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  </div>
                </div>
              </div>

              <div>
                <label
                  htmlFor="contact-message"
                  className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-secondary"
                >
                  Detailed Message <span className="text-red-500">*</span>
                </label>
                <textarea
                  id="contact-message"
                  rows={5}
                  className="w-full resize-y rounded-xl border border-border-default bg-canvas p-4 text-sm text-ink-primary placeholder:text-ink-muted transition-all duration-200 hover:border-border-hover focus:border-tier-pro focus:bg-surface focus:outline-none focus:ring-4 focus:ring-tier-pro/10"
                  placeholder="Please describe your requirements, team size, or questions in detail..."
                  value={message}
                  onChange={(e) => setMessage(e.target.value)}
                  required
                />
              </div>

              <div className="pt-2">
                <button
                  type="submit"
                  disabled={loading}
                  className="group flex w-full items-center justify-center gap-2 rounded-xl bg-brand-primary py-3.5 px-6 font-sans text-sm font-semibold text-brand-primary-fg shadow-sm transition-all duration-200 hover:bg-brand-primary-hover hover:shadow-md active:scale-[0.99] disabled:opacity-50 disabled:pointer-events-none cursor-pointer"
                >
                  {loading ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      <span>Sending Message...</span>
                    </>
                  ) : (
                    <>
                      <span>Send Message</span>
                      <Send className="h-4 w-4 transition-transform duration-200 group-hover:translate-x-0.5" />
                    </>
                  )}
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </main>
  );
};

