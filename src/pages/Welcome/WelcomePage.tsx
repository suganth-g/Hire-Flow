import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '@/context/AuthContext';
import { BrandLogo } from '@/components/common/BrandLogo';
import {
  ArrowRight,
  Code2,
  Video,
  Sparkles,
  Building2,
  ShieldCheck,
  Blocks,
} from 'lucide-react';

const capabilities = [
  {
    icon: Building2,
    title: 'Multi-Tenant ATS & Pipelines',
    description: 'Manage job postings, candidate stages, onboarding, and organization workspaces with strict tenant isolation.',
  },
  {
    icon: Code2,
    title: 'Secure Coding Engine',
    description: 'Evaluate engineering candidates with multi-language coding assessments, test suites, and isolated Judge0 execution.',
  },
  {
    icon: Video,
    title: 'Real-Time Interviews & WebRTC',
    description: 'Conduct live technical interviews with collaborative coding, consent-verified recordings, and structured scorecards.',
  },
  {
    icon: Sparkles,
    title: 'AI Interview Intelligence',
    description: 'Resume parsing, candidate-job match explanations, interview prep, and workflow automations with human oversight.',
  },
  {
    icon: Blocks,
    title: 'Public API v2 & Marketplace',
    description: 'Integrate external tools using OAuth 2.0 PKCE, scoped API keys, SSRF-hardened webhooks, and partner apps.',
  },
  {
    icon: ShieldCheck,
    title: 'Enterprise White-Label & SSO',
    description: 'Customize tenant branding, DNS-verified custom domains, OIDC/SAML 2.0 SSO, and privacy retention governance.',
  },
];

export const WelcomePage: React.FC = () => {
  const { isAuthenticated } = useAuth();

  return (
    <div className="min-h-screen bg-white text-slate-900 flex flex-col">
      <header className="border-b border-slate-200 bg-white/95 backdrop-blur-xs sticky top-0 z-30">
        <div className="max-w-6xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between">
          <Link to="/welcome" className="inline-flex items-center">
            <BrandLogo />
          </Link>
          <div className="flex items-center gap-3">
            {isAuthenticated ? (
              <Link
                to="/dashboard"
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold px-4 py-2 transition-colors"
              >
                Open Dashboard <ArrowRight className="h-4 w-4" />
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-sm font-medium px-4 py-2 transition-colors"
                >
                  Sign In
                </Link>
                <Link
                  to="/register"
                  className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold px-4 py-2 transition-colors"
                >
                  Get Started <ArrowRight className="h-4 w-4" />
                </Link>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="flex-1">
        <section className="bg-slate-50 border-b border-slate-200 py-16 sm:py-24 px-4 sm:px-6">
          <div className="max-w-4xl mx-auto text-center space-y-6">
            <div className="mx-auto w-24 h-24 rounded-3xl bg-white border border-slate-200 shadow-md p-3 flex items-center justify-center">
              <img
                src="/hireflow-logo.jpg"
                alt="HireFlow Official Logo"
                className="w-full h-full object-contain"
              />
            </div>

            <div className="inline-flex items-center gap-2 rounded-full bg-blue-50 border border-blue-200 px-3.5 py-1 text-xs font-semibold text-blue-700">
              Enterprise Recruitment, Coding Assessment &amp; Interview OS
            </div>

            <h1 className="text-3xl sm:text-5xl font-bold tracking-tight text-slate-900">
              Smart Hiring. Better Talent. Faster Decisions.
            </h1>

            <p className="text-base sm:text-lg text-slate-600 max-w-2xl mx-auto">
              Welcome to <span className="font-semibold text-slate-900">HireFlow</span> — the unified enterprise SaaS platform for applicant tracking, secure coding evaluations, live technical interviews, AI insights, and ecosystem integrations.
            </p>

            <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
              {isAuthenticated ? (
                <Link
                  to="/dashboard"
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold px-6 py-3 shadow-sm transition-colors"
                >
                  Go to Workspace Dashboard <ArrowRight className="h-4 w-4" />
                </Link>
              ) : (
                <>
                  <Link
                    to="/register"
                    className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold px-6 py-3 shadow-sm transition-colors"
                  >
                    Create Enterprise Account <ArrowRight className="h-4 w-4" />
                  </Link>
                  <Link
                    to="/login"
                    className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-100 text-slate-800 text-sm font-semibold px-6 py-3 transition-colors"
                  >
                    Sign In to Existing Workspace
                  </Link>
                </>
              )}
            </div>
          </div>
        </section>

        <section className="max-w-6xl mx-auto px-4 sm:px-6 py-16">
          <div className="text-center mb-10">
            <h2 className="text-2xl font-bold text-slate-900">Built for Global Hiring Teams</h2>
            <p className="text-sm text-slate-500 mt-1.5">
              Everything required from candidate application to verified hire in one secure platform.
            </p>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {capabilities.map((cap) => {
              const Icon = cap.icon;
              return (
                <div
                  key={cap.title}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs hover:border-blue-200 transition-colors"
                >
                  <div className="h-10 w-10 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-600 mb-4">
                    <Icon className="h-5 w-5" />
                  </div>
                  <h3 className="text-base font-semibold text-slate-900">{cap.title}</h3>
                  <p className="text-sm text-slate-600 mt-1.5 leading-relaxed">{cap.description}</p>
                </div>
              );
            })}
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 bg-slate-50 py-6 px-4 sm:px-6">
        <div className="max-w-6xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-slate-500">
          <span>HireFlow Enterprise Recruitment Platform</span>
          <span>Secure Multi-Tenant Architecture • API v2 • White-Label Ready</span>
        </div>
      </footer>
    </div>
  );
};
