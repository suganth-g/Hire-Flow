import React, { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Tag, MessageSquare, Briefcase, Layers, CheckCircle2, PhoneCall, ShieldCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Avatar } from '@/components/common/Avatar';
import { useToast } from '@/components/common/Toast';
import { crmApi, enterpriseApi } from '@/services/hireflowApi';

export const CandidateCRMProfilePage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const profileId = Number(id);
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [newTag, setNewTag] = useState('');
  const [newNote, setNewNote] = useState('');
  const [actType, setActType] = useState('FOLLOW_UP');
  const [actSubject, setActSubject] = useState('');
  const [selectedJobId, setSelectedJobId] = useState('');
  const [selectedPoolId, setSelectedPoolId] = useState('');
  const [recruiterAssign, setRecruiterAssign] = useState('');

  const { data: detail, isLoading } = useQuery({
    queryKey: ['phase19-crm-detail', profileId],
    queryFn: () => crmApi.getCandidateDetail(profileId),
    enabled: Number.isFinite(profileId) && profileId > 0,
  });

  const { data: jobs = [] } = useQuery({
    queryKey: ['phase19-org-jobs'],
    queryFn: () => enterpriseApi.listJobs(1),
    retry: false,
  });

  const { data: pools = [] } = useQuery({
    queryKey: ['phase19-pools-for-profile'],
    queryFn: () => crmApi.listPools(),
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['phase19-crm-detail', profileId] });
    queryClient.invalidateQueries({ queryKey: ['phase19-crm-candidates'] });
  };

  const addTagMutation = useMutation({
    mutationFn: () => crmApi.addTag(profileId, newTag),
    onSuccess: () => { toast({ title: 'Tag added', type: 'success' }); setNewTag(''); refresh(); },
  });

  const addNoteMutation = useMutation({
    mutationFn: () => crmApi.addNote(profileId, newNote),
    onSuccess: () => { toast({ title: 'Recruiter note added', type: 'success' }); setNewNote(''); refresh(); },
  });

  const addActMutation = useMutation({
    mutationFn: () => crmApi.addActivity(profileId, { activityType: actType, subject: actSubject, outcome: 'LOGGED' }),
    onSuccess: () => { toast({ title: 'Activity recorded', type: 'success' }); setActSubject(''); refresh(); },
  });

  const linkJobMutation = useMutation({
    mutationFn: () => crmApi.linkJob(profileId, Number(selectedJobId || jobs[0]?.id)),
    onSuccess: () => { toast({ title: 'Candidate linked to job', type: 'success' }); refresh(); },
  });

  const assignPoolMutation = useMutation({
    mutationFn: () => crmApi.assignPoolMembers(Number(selectedPoolId || pools[0]?.id), { candidateProfileIds: [profileId] }),
    onSuccess: () => { toast({ title: 'Added to talent pool', type: 'success' }); refresh(); },
  });

  const assignRecruiterMutation = useMutation({
    mutationFn: () => crmApi.updateCandidate(profileId, { assignedRecruiterEmail: recruiterAssign }),
    onSuccess: () => { toast({ title: 'Assigned recruiter updated', type: 'success' }); setRecruiterAssign(''); refresh(); },
  });

  if (isLoading || !detail) {
    return <div className="h-56 rounded-2xl border border-slate-200 bg-white animate-pulse" />;
  }

  const p = detail.profile;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Button size="sm" variant="outline" onClick={() => navigate('/crm')}>
            <ArrowLeft className="h-4 w-4" /> CRM Directory
          </Button>
          <Avatar name={p.fullName} size="lg" />
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-xl font-bold text-slate-900">{p.fullName}</h1>
              <Badge variant="primary">{p.engagementStatus}</Badge>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              {p.email} {p.phone ? `• ${p.phone}` : ''} {p.location ? `• ${p.location}` : ''}
            </p>
          </div>
        </div>
        <Button size="sm" variant="outline" onClick={() => navigate('/crm/privacy')}>
          <ShieldCheck className="h-4 w-4" /> Consent & Privacy
        </Button>
      </div>

      {/* Overview & Transparent Engagement Indicator */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="lg:col-span-2">
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Candidate Profile & Background</h2>
            <Badge variant="outline">Source: {p.primarySource}</Badge>
          </CardHeader>
          <CardContent className="space-y-3 text-sm text-slate-700">
            <p><span className="font-semibold text-slate-900">Headline:</span> {p.headline || 'Not provided'}</p>
            <p><span className="font-semibold text-slate-900">Skills:</span> {p.skills || 'Not provided'} ({p.experienceYears} yrs)</p>
            <p><span className="font-semibold text-slate-900">Current Role:</span> {detail.currentTitle || '-'} {detail.currentCompany ? `@ ${detail.currentCompany}` : ''}</p>
            <p><span className="font-semibold text-slate-900">Work Experience:</span> {detail.workExperience || 'Optional text not supplied'}</p>
            <p><span className="font-semibold text-slate-900">Education:</span> {detail.education || 'Optional text not supplied'}</p>
            <div className="flex flex-wrap gap-3 text-xs text-blue-600 pt-1">
              {detail.linkedinUrl && <a href={detail.linkedinUrl} target="_blank" rel="noreferrer" className="hover:underline">LinkedIn</a>}
              {detail.githubUrl && <a href={detail.githubUrl} target="_blank" rel="noreferrer" className="hover:underline">GitHub</a>}
              {detail.portfolioUrl && <a href={detail.portfolioUrl} target="_blank" rel="noreferrer" className="hover:underline">Portfolio</a>}
              {detail.resumeUrl && <a href={detail.resumeUrl} target="_blank" rel="noreferrer" className="hover:underline">Resume</a>}
            </div>
            <div className="flex flex-wrap items-center gap-2 pt-2 border-t border-slate-100">
              {p.tags.map((t) => <Badge key={t} variant="primary">{t}</Badge>)}
              <input value={newTag} onChange={(e) => setNewTag(e.target.value)} placeholder="Add tag..." className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs" />
              <Button size="sm" variant="outline" onClick={() => addTagMutation.mutate()} disabled={!newTag.trim()}>
                <Tag className="h-3 w-3" /> Add
              </Button>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Relationship & Ownership</h2>
          </CardHeader>
          <CardContent className="space-y-4 text-xs">
            <div className="rounded-xl border border-blue-200 bg-blue-50/50 p-3 space-y-1">
              <p className="font-semibold text-slate-900">Engagement Indicator: {p.engagementScore}/100</p>
              <p className="text-slate-600">{p.engagementSummary}</p>
            </div>
            <div className="space-y-1.5">
              <label className="font-medium text-slate-700">Assigned Recruiter: {p.assignedRecruiterEmail || 'Unassigned'}</label>
              <div className="flex gap-1.5">
                <input value={recruiterAssign} onChange={(e) => setRecruiterAssign(e.target.value)} placeholder="recruiter@org.com" className="flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs" />
                <Button size="sm" variant="outline" onClick={() => assignRecruiterMutation.mutate()} disabled={!recruiterAssign.trim()}>Assign</Button>
              </div>
            </div>
            <div className="space-y-1.5">
              <label className="font-medium text-slate-700">Link to Job</label>
              <div className="flex gap-1.5">
                <select value={selectedJobId} onChange={(e) => setSelectedJobId(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2 py-1.5 text-xs">
                  {jobs.map((j: { id: number; title: string }) => <option key={j.id} value={String(j.id)}>{j.title}</option>)}
                </select>
                <Button size="sm" variant="secondary" disabled={!jobs.length} onClick={() => linkJobMutation.mutate()}>
                  <Briefcase className="h-3.5 w-3.5" /> Link
                </Button>
              </div>
            </div>
            <div className="space-y-1.5">
              <label className="font-medium text-slate-700">Add to Talent Pool</label>
              <div className="flex gap-1.5">
                <select value={selectedPoolId} onChange={(e) => setSelectedPoolId(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2 py-1.5 text-xs">
                  {pools.map((tp) => <option key={tp.id} value={String(tp.id)}>{tp.name}</option>)}
                </select>
                <Button size="sm" variant="secondary" disabled={!pools.length} onClick={() => assignPoolMutation.mutate()}>
                  <Layers className="h-3.5 w-3.5" /> Add
                </Button>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Notes & Activity Logging */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <MessageSquare className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Recruiter Notes ({detail.notes.length})</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex gap-2">
              <input value={newNote} onChange={(e) => setNewNote(e.target.value)} placeholder="Write team note..." className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-sm" />
              <Button size="sm" onClick={() => addNoteMutation.mutate()} disabled={!newNote.trim()}>Save Note</Button>
            </div>
            <div className="divide-y divide-slate-100 max-h-60 overflow-y-auto">
              {detail.notes.map((n) => (
                <div key={n.id} className="py-2.5 text-xs">
                  <p className="text-slate-800">{n.noteBody}</p>
                  <p className="text-slate-400 mt-1">{n.authorEmail} • {new Date(n.createdAt).toLocaleString()}</p>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <PhoneCall className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Relationship History & Follow-ups ({detail.activities.length})</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="grid grid-cols-3 gap-2">
              <select value={actType} onChange={(e) => setActType(e.target.value)} className="rounded-xl border border-slate-200 px-2 py-2 text-xs">
                <option value="FOLLOW_UP">FOLLOW_UP</option>
                <option value="CALL">CALL</option>
                <option value="MEETING">MEETING</option>
              </select>
              <input value={actSubject} onChange={(e) => setActSubject(e.target.value)} placeholder="Activity summary..." className="col-span-2 rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            </div>
            <Button size="sm" onClick={() => addActMutation.mutate()} disabled={!actSubject.trim()}>
              <CheckCircle2 className="h-3.5 w-3.5" /> Log Activity
            </Button>
            <div className="divide-y divide-slate-100 max-h-56 overflow-y-auto">
              {detail.activities.map((a) => (
                <div key={a.id} className="py-2.5 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-slate-900">{a.subject}</span>
                    <Badge variant="outline">{a.activityType}</Badge>
                  </div>
                  <p className="text-slate-400 mt-0.5">{a.actorEmail} • {new Date(a.occurredAt).toLocaleString()}</p>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
