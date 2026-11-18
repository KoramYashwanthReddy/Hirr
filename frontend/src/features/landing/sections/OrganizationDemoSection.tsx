import React, { useState } from 'react';
import { Send, CheckCircle2, AlertCircle, Loader2, Sparkles } from 'lucide-react';
import { landingApi } from '../api/landing.api';
import { landingStyles } from '../styles/landing.styles';

export const OrganizationDemoSection: React.FC = () => {
  const [companyName, setCompanyName] = useState('');
  const [workEmail, setWorkEmail] = useState('');
  const [teamSize, setTeamSize] = useState('11-50');
  const [hiringGoal, setHiringGoal] = useState('');
  const [loading, setLoading] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!companyName.trim()) {
      setErrorMessage('Please enter your company name.');
      return;
    }
    if (!workEmail.trim() || !workEmail.includes('@')) {
      setErrorMessage('Please provide a valid work email address.');
      return;
    }

    setLoading(true);
    setErrorMessage(null);

    try {
      await landingApi.submitContact({
        name: companyName.trim(),
        email: workEmail.trim(),
        subject: `Enterprise Workspace Demo Request: ${companyName.trim()} (${teamSize})`,
        message: `Company: ${companyName.trim()}\nWork Email: ${workEmail.trim()}\nTeam Size: ${teamSize}\nHiring Needs: ${hiringGoal.trim() || 'General Enterprise Onboarding'}`,
        category: 'ORGANIZATION_DEMO',
      });
      setSubmitted(true);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(
        error.message || 'Failed to submit demo request. Please try again or email enterprise@hirr.com.'
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <section id="demo-inquiry" className="border-b border-border-default bg-surface py-16 md:py-20">
      <div className={landingStyles.container}>
        <div className="mx-auto max-w-4xl rounded-3xl border border-border-default bg-band p-8 md:p-12 shadow-sm">
          <div className="grid grid-cols-1 gap-10 md:grid-cols-2 items-center">
            {/* Left Column: Copy & Value Proposition */}
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full border border-tier-pro-border bg-tier-pro-bg px-3 py-1 font-mono text-xs font-bold text-tier-pro uppercase">
                <Sparkles size={12} />
                ENTERPRISE CONSULTATION
              </span>

              <h2 className="mt-4 font-display text-2xl font-bold tracking-tight text-ink-primary md:text-3xl">
                See Hirr in Action for Your Organization
              </h2>

              <p className="mt-3 font-sans text-sm leading-relaxed text-ink-secondary">
                Request a dedicated 20-minute executive briefing with our talent infrastructure architects.
                We will walk through custom evaluation rubrics, RBAC seat allocation, and calendar integrations.
              </p>

              <div className="mt-6 flex flex-col gap-2.5 text-xs font-medium text-ink-primary">
                <div className="flex items-center gap-2">
                  <CheckCircle2 size={16} className="text-status-success-fg shrink-0" />
                  <span>Custom rubric scorecard consultation</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 size={16} className="text-status-success-fg shrink-0" />
                  <span>Complimentary 30-day verified employer trial</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 size={16} className="text-status-success-fg shrink-0" />
                  <span>Dedicated Slack / Teams support channel</span>
                </div>
              </div>
            </div>

            {/* Right Column: Live Form */}
            <div className="rounded-2xl border border-border-default bg-surface p-6 shadow-sm">
              {submitted ? (
                <div className="text-center py-6">
                  <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-status-success-bg text-status-success-fg">
                    <CheckCircle2 size={24} />
                  </div>
                  <h3 className="font-display text-lg font-bold text-ink-primary">
                    Demo Request Dispatched!
                  </h3>
                  <p className="mt-2 text-xs text-ink-secondary leading-relaxed">
                    Thank you! Our enterprise solutions team has received your inquiry for{' '}
                    <strong>{companyName}</strong> and will reach out to <strong>{workEmail}</strong> within 4 hours.
                  </p>
                  <button
                    type="button"
                    onClick={() => {
                      setSubmitted(false);
                      setCompanyName('');
                      setWorkEmail('');
                      setHiringGoal('');
                    }}
                    className="mt-5 text-xs font-semibold text-tier-pro hover:underline"
                  >
                    Submit another request
                  </button>
                </div>
              ) : (
                <form onSubmit={handleSubmit} className="flex flex-col gap-4">
                  {errorMessage && (
                    <div className="flex items-start gap-2 rounded-lg border border-status-error-border bg-status-error-bg p-3 text-xs text-status-error-fg">
                      <AlertCircle size={15} className="mt-0.5 shrink-0" />
                      <span>{errorMessage}</span>
                    </div>
                  )}

                  <div>
                    <label className="block text-xs font-semibold text-ink-primary mb-1">
                      Company Name *
                    </label>
                    <input
                      type="text"
                      required
                      placeholder="e.g. Acme Technologies, Inc."
                      value={companyName}
                      onChange={(e) => setCompanyName(e.target.value)}
                      className="w-full rounded-lg border border-border-default bg-surface px-3 py-2 text-xs text-ink-primary placeholder:text-ink-muted focus:border-tier-pro focus:outline-none"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-ink-primary mb-1">
                      Work Email *
                    </label>
                    <input
                      type="email"
                      required
                      placeholder="you@company.com"
                      value={workEmail}
                      onChange={(e) => setWorkEmail(e.target.value)}
                      className="w-full rounded-lg border border-border-default bg-surface px-3 py-2 text-xs text-ink-primary placeholder:text-ink-muted focus:border-tier-pro focus:outline-none"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-ink-primary mb-1">
                      Organization Size
                    </label>
                    <select
                      value={teamSize}
                      onChange={(e) => setTeamSize(e.target.value)}
                      className="w-full rounded-lg border border-border-default bg-surface px-3 py-2 text-xs text-ink-primary focus:border-tier-pro focus:outline-none"
                    >
                      <option value="1-10">1 - 10 employees</option>
                      <option value="11-50">11 - 50 employees</option>
                      <option value="51-200">51 - 200 employees</option>
                      <option value="201-1000">201 - 1,000 employees</option>
                      <option value="1000+">1,000+ employees (Enterprise)</option>
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-ink-primary mb-1">
                      Current Hiring Priorities (Optional)
                    </label>
                    <textarea
                      rows={2}
                      placeholder="e.g. Scaling frontend engineering, reducing time-to-hire..."
                      value={hiringGoal}
                      onChange={(e) => setHiringGoal(e.target.value)}
                      className="w-full rounded-lg border border-border-default bg-surface px-3 py-2 text-xs text-ink-primary placeholder:text-ink-muted focus:border-tier-pro focus:outline-none resize-none"
                    />
                  </div>

                  <button
                    type="submit"
                    disabled={loading}
                    className="mt-1 flex items-center justify-center gap-2 rounded-lg bg-ink-primary px-4 py-2.5 text-xs font-bold text-surface shadow hover:bg-ink-primary/90 disabled:opacity-50 transition-colors"
                  >
                    {loading ? (
                      <>
                        <Loader2 size={14} className="animate-spin" />
                        <span>Connecting to Enterprise API...</span>
                      </>
                    ) : (
                      <>
                        <span>Request Executive Demo</span>
                        <Send size={13} />
                      </>
                    )}
                  </button>
                </form>
              )}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
};
