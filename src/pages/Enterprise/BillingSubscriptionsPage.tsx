import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { billingApi, onboardingApi, subscriptionApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import {
  CreditCard,
  Check,
  AlertTriangle,
  Receipt,
  Sparkles,
  BarChart2,
} from 'lucide-react';

export const BillingSubscriptionsPage: React.FC = () => {
  const { toast } = useToast();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [billingCycle, setBillingCycle] = useState<'MONTHLY' | 'ANNUAL'>('MONTHLY');

  const { data: onboarding } = useQuery({
    queryKey: ['onboarding-status'],
    queryFn: () => onboardingApi.getStatus(),
  });

  const orgId = onboarding?.organizationId;

  const { data: plans = [] } = useQuery({
    queryKey: ['subscription-plans'],
    queryFn: subscriptionApi.listPlans,
  });

  const { data: currentSub, isLoading } = useQuery({
    queryKey: ['current-subscription', orgId],
    queryFn: () => subscriptionApi.getCurrent(orgId),
    enabled: !!onboarding?.hasOrganization,
  });

  const { data: usage } = useQuery({
    queryKey: ['subscription-usage', orgId],
    queryFn: () => subscriptionApi.getUsage(orgId),
    enabled: !!onboarding?.hasOrganization,
  });

  const { data: invoices = [] } = useQuery({
    queryKey: ['billing-invoices', orgId],
    queryFn: () => billingApi.listInvoices(orgId),
    enabled: !!onboarding?.hasOrganization,
  });

  const refreshBilling = () => {
    queryClient.invalidateQueries({ queryKey: ['current-subscription'] });
    queryClient.invalidateQueries({ queryKey: ['subscription-usage'] });
    queryClient.invalidateQueries({ queryKey: ['billing-invoices'] });
  };

  const trialMutation = useMutation({
    mutationFn: (planCode: string) => subscriptionApi.startTrial(planCode, orgId),
    onSuccess: () => {
      toast({ title: 'Free trial started', type: 'success' });
      refreshBilling();
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to start trial';
      toast({ title: msg, type: 'error' });
    },
  });

  const checkoutMutation = useMutation({
    mutationFn: (planCode: string) =>
      billingApi.checkout({
        organizationId: orgId,
        planCode,
        billingCycle,
      }),
    onSuccess: (res) => {
      if (res.checkoutUrl) {
        window.location.href = res.checkoutUrl;
        return;
      }
      toast({
        title: res.status,
        description: res.message,
        type: res.verified ? 'success' : 'info',
      });
      refreshBilling();
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Checkout initialization failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const cancelMutation = useMutation({
    mutationFn: () => subscriptionApi.cancel(orgId, false),
    onSuccess: () => {
      toast({ title: 'Subscription set to cancel at period end', type: 'info' });
      refreshBilling();
    },
  });

  if (onboarding && !onboarding.hasOrganization) {
    return (
      <div className="p-8 rounded-2xl bg-white border border-slate-200 max-w-2xl space-y-4">
        <h1 className="text-xl font-bold text-slate-900">Billing &amp; Subscriptions</h1>
        <p className="text-sm text-slate-600">
          You have not registered an organization workspace yet. Complete organization onboarding to manage plans, quotas, and invoices.
        </p>
        <button
          onClick={() => navigate('/onboarding')}
          className="px-4 py-2 rounded-xl bg-blue-600 text-white text-sm font-semibold cursor-pointer"
        >
          Go to Organization Onboarding
        </button>
      </div>
    );
  }

  const usageBars = usage
    ? [
        { label: 'Active Jobs', used: usage.activeJobs, limit: usage.maxJobs },
        { label: 'Recruiter Seats', used: usage.recruiterSeats, limit: usage.maxUsers },
        { label: 'Candidates', used: usage.candidateRecords, limit: usage.maxCandidates },
        { label: 'Monthly Interviews', used: usage.monthlyInterviews, limit: usage.maxInterviewsPerMonth },
        { label: 'Coding Assessments', used: usage.codingAssessments, limit: usage.maxAssessments },
        { label: 'AI Calls', used: usage.aiCalls, limit: usage.maxAiCalls },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Subscriptions, Usage &amp; Billing</h1>
          <p className="text-sm text-slate-500 mt-1">
            Manage plan tiers, resource limits, invoice ledger, and verified payment status
          </p>
        </div>
        <div className="inline-flex rounded-xl border border-slate-200 bg-white p-1 self-start">
          {(['MONTHLY', 'ANNUAL'] as const).map((cycle) => (
            <button
              key={cycle}
              onClick={() => setBillingCycle(cycle)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold cursor-pointer ${
                billingCycle === cycle ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-50'
              }`}
            >
              {cycle === 'ANNUAL' ? 'Annual (Save 17%)' : 'Monthly'}
            </button>
          ))}
        </div>
      </div>

      {/* Current Plan Banner */}
      {isLoading ? (
        <div className="h-28 rounded-2xl bg-white border border-slate-200 animate-pulse" />
      ) : currentSub ? (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <div className="p-3 rounded-xl bg-blue-50 text-blue-600">
                <CreditCard className="w-5 h-5" />
              </div>
              <div>
                <div className="flex items-center gap-2">
                  <h2 className="text-lg font-bold text-slate-900">
                    {currentSub.organizationName} — {currentSub.planName}
                  </h2>
                  <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200">
                    {currentSub.status}
                  </span>
                </div>
                <p className="text-xs text-slate-500 mt-0.5">
                  Cycle: {currentSub.billingCycle}
                  {currentSub.currentPeriodEnd ? ` • Renews/Ends: ${new Date(currentSub.currentPeriodEnd).toLocaleDateString()}` : ''}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              {!currentSub.trialEndsAt && (
                <button
                  onClick={() => trialMutation.mutate('PROFESSIONAL')}
                  className="px-3.5 py-2 rounded-xl bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                >
                  <Sparkles className="w-3.5 h-3.5" /> Start 14-Day Pro Trial
                </button>
              )}
              {currentSub.status !== 'CANCELLED' && !currentSub.cancelAtPeriodEnd && (
                <button
                  onClick={() => cancelMutation.mutate()}
                  className="px-3.5 py-2 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-medium cursor-pointer"
                >
                  Cancel Renewal
                </button>
              )}
            </div>
          </div>

          {!currentSub.gatewayConfigured && (
            <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-xs flex items-start gap-2.5">
              <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
              <div>
                <strong>Payment Gateway Credentials Not Configured:</strong> Paid checkout sessions cannot process live charges until{' '}
                <code>STRIPE_SECRET_KEY</code> and <code>STRIPE_WEBHOOK_SECRET</code> are set on the backend. Free plans and trials remain active.
              </div>
            </div>
          )}

          {currentSub.status === 'PAST_DUE' && (
            <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-red-700 text-xs">
              Payment failed — grace period active until{' '}
              {currentSub.gracePeriodEndsAt ? new Date(currentSub.gracePeriodEndsAt).toLocaleDateString() : 'N/A'}.
            </div>
          )}
        </div>
      ) : null}

      {/* Usage Quotas */}
      {usageBars.length > 0 && (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <BarChart2 className="w-4 h-4 text-blue-600" />
            <h2>Current Period Usage ({usage?.periodMonth})</h2>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {usageBars.map((item) => {
              const pct = item.limit > 0 ? Math.min(100, Math.round((item.used / item.limit) * 100)) : 0;
              return (
                <div key={item.label} className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-medium text-slate-700">{item.label}</span>
                    <span className="font-semibold text-slate-900">
                      {item.used} / {item.limit}
                    </span>
                  </div>
                  <div className="h-2 rounded-full bg-slate-200 overflow-hidden">
                    <div
                      className={`h-full ${pct >= 90 ? 'bg-red-500' : 'bg-blue-600'}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Plans Catalog */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {plans.map((plan) => {
          const price = billingCycle === 'ANNUAL' ? plan.annualPriceCents : plan.monthlyPriceCents;
          const isCurrent = currentSub?.planCode === plan.code;
          return (
            <div
              key={plan.id}
              className={`p-5 rounded-2xl bg-white border shadow-xs flex flex-col justify-between space-y-4 ${
                isCurrent ? 'border-blue-600 ring-1 ring-blue-600' : 'border-slate-200'
              }`}
            >
              <div className="space-y-3">
                <div className="flex items-center justify-between">
                  <h3 className="font-bold text-slate-900">{plan.name}</h3>
                  {isCurrent && (
                    <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700">
                      Current
                    </span>
                  )}
                </div>
                <div>
                  <span className="text-2xl font-bold text-slate-900">
                    ${(price / 100).toFixed(0)}
                  </span>
                  <span className="text-xs text-slate-500">/{billingCycle === 'ANNUAL' ? 'yr' : 'mo'}</span>
                </div>
                <p className="text-xs text-slate-500">{plan.description}</p>
                <ul className="space-y-1.5 text-xs text-slate-700 pt-2 border-t border-slate-100">
                  <li className="flex items-center gap-1.5"><Check className="w-3.5 h-3.5 text-blue-600" /> Up to {plan.maxUsers} seats</li>
                  <li className="flex items-center gap-1.5"><Check className="w-3.5 h-3.5 text-blue-600" /> {plan.maxJobs} active jobs</li>
                  <li className="flex items-center gap-1.5"><Check className="w-3.5 h-3.5 text-blue-600" /> {plan.maxInterviewsPerMonth} interviews/mo</li>
                  {plan.features.split(',').slice(0, 3).map((f) => (
                    <li key={f} className="flex items-center gap-1.5"><Check className="w-3.5 h-3.5 text-blue-600" /> {f.trim()}</li>
                  ))}
                </ul>
              </div>
              <button
                onClick={() => checkoutMutation.mutate(plan.code)}
                disabled={checkoutMutation.isPending || isCurrent}
                className={`w-full py-2 rounded-xl text-xs font-semibold cursor-pointer ${
                  isCurrent
                    ? 'bg-slate-100 text-slate-500 cursor-default'
                    : 'bg-blue-600 hover:bg-blue-700 text-white'
                }`}
              >
                {isCurrent ? 'Active Plan' : price === 0 ? 'Switch to Free' : 'Select Plan'}
              </button>
            </div>
          );
        })}
      </div>

      {/* Invoices Table */}
      <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
        <div className="flex items-center gap-2 font-semibold text-slate-900">
          <Receipt className="w-4 h-4 text-blue-600" />
          <h2>Billing History &amp; Invoices</h2>
        </div>
        {invoices.length === 0 ? (
          <p className="text-xs text-slate-500">No invoices generated yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase">
                  <th className="py-2.5 pr-4">Invoice</th>
                  <th className="py-2.5 pr-4">Plan</th>
                  <th className="py-2.5 pr-4">Amount</th>
                  <th className="py-2.5 pr-4">Status</th>
                  <th className="py-2.5">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {invoices.map((inv) => (
                  <tr key={inv.id}>
                    <td className="py-2.5 pr-4 font-semibold text-slate-900">{inv.invoiceNumber}</td>
                    <td className="py-2.5 pr-4 text-slate-700">{inv.planCode}</td>
                    <td className="py-2.5 pr-4 text-slate-900">${(inv.amountCents / 100).toFixed(2)} {inv.currency}</td>
                    <td className="py-2.5 pr-4">
                      <span className={`px-2 py-0.5 rounded-full font-medium ${
                        inv.status === 'PAID' ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-700'
                      }`}>
                        {inv.status}
                      </span>
                    </td>
                    <td className="py-2.5 text-slate-500">{new Date(inv.createdAt).toLocaleDateString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
