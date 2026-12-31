import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { UserCheck, ShieldAlert, Plus } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi, enterpriseApi } from '@/services/hireflowApi';

export const ReferralManagementPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [candName, setCandName] = useState('');
  const [candEmail, setCandEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [skills, setSkills] = useState('Java, Spring Boot');
  const [jobId, setJobId] = useState('');
  const [comments, setComments] = useState('');

  const { data: dashboard, isLoading } = useQuery({
    queryKey: ['phase19-referrals'],
    queryFn: () => crmApi.getReferralDashboard(),
  });

  const { data: jobs = [] } = useQuery({
    queryKey: ['phase19-jobs-ref'],
    queryFn: () => enterpriseApi.listJobs(1),
    retry: false,
  });

  const submitMutation = useMutation({
    mutationFn: () => crmApi.submitReferral({
      candidateName: candName,
      candidateEmail: candEmail,
      phone,
      skills,
      jobId: jobId ? Number(jobId) : undefined,
      comments,
    }),
    onSuccess: () => {
      toast({ title: 'Employee referral submitted', type: 'success' });
      setCandName('');
      setCandEmail('');
      setComments('');
      queryClient.invalidateQueries({ queryKey: ['phase19-referrals'] });
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => crmApi.updateReferralStatus(id, status),
    onSuccess: () => {
      toast({ title: 'Referral status updated', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-referrals'] });
    },
    onError: () => toast({ title: 'Only authorized recruiters may advance referral statuses', type: 'error' }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Employee Referral Management</h1>
        <p className="text-sm text-slate-500 mt-1">
          Submit referrals securely with strict privacy boundaries hiding confidential evaluation feedback from referrers.
        </p>
      </div>

      {dashboard && (
        <div className="grid grid-cols-2 lg:grid-cols-5 gap-3">
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Total Referrals</p><p className="text-xl font-bold text-slate-900 mt-1">{dashboard.totalReferrals}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Submitted</p><p className="text-xl font-bold text-blue-600 mt-1">{dashboard.pendingReferrals}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Under Review</p><p className="text-xl font-bold text-amber-600 mt-1">{dashboard.underReviewReferrals}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Interviewing</p><p className="text-xl font-bold text-indigo-600 mt-1">{dashboard.interviewStageReferrals}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Completed</p><p className="text-xl font-bold text-emerald-600 mt-1">{dashboard.completedReferrals}</p></CardContent></Card>
        </div>
      )}

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <UserCheck className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Submit Employee Referral</h2>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <input value={candName} onChange={(e) => setCandName(e.target.value)} placeholder="Candidate full name *" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={candEmail} onChange={(e) => setCandEmail(e.target.value)} placeholder="Candidate email *" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="Phone (optional)" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input value={skills} onChange={(e) => setSkills(e.target.value)} placeholder="Primary skills" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <select value={jobId} onChange={(e) => setJobId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
              <option value="">General Talent Pool Referral</option>
              {jobs.map((j: { id: number; title: string }) => <option key={j.id} value={String(j.id)}>{j.title}</option>)}
            </select>
          </div>
          <textarea value={comments} onChange={(e) => setComments(e.target.value)} rows={2} placeholder="Endorsement / context..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <Button size="sm" disabled={!candName.trim() || !candEmail.trim() || submitMutation.isPending} onClick={() => submitMutation.mutate()}>
            <Plus className="h-4 w-4" /> Submit Referral
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader><h2 className="text-base font-semibold text-slate-900">Referral Pipeline</h2></CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {isLoading ? (
            <p className="p-6 text-sm text-slate-500">Loading referrals...</p>
          ) : !dashboard || dashboard.referrals.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No referrals recorded yet.</p>
          ) : (
            dashboard.referrals.map((r) => (
              <div key={r.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{r.candidateName}</span>
                    <Badge variant="primary">{r.referralStatus}</Badge>
                    {r.confidentialFieldsRedacted && (
                      <Badge variant="outline"><ShieldAlert className="h-3 w-3 mr-1" />Confidential Redacted</Badge>
                    )}
                  </div>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {r.candidateEmail} • Job: {r.jobTitle} • Referrer: {r.referrerEmail}
                  </p>
                  {r.comments && <p className="text-xs text-slate-600 mt-1">{r.comments}</p>}
                </div>
                {!r.confidentialFieldsRedacted && (
                  <div className="flex gap-1.5">
                    <Button size="sm" variant="outline" onClick={() => updateMutation.mutate({ id: r.id, status: 'UNDER_REVIEW' })}>Review</Button>
                    <Button size="sm" variant="secondary" onClick={() => updateMutation.mutate({ id: r.id, status: 'INTERVIEWING' })}>Interviewing</Button>
                    <Button size="sm" variant="success" onClick={() => updateMutation.mutate({ id: r.id, status: 'COMPLETED' })}>Complete</Button>
                  </div>
                )}
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
