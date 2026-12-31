import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Users, Plus, Search, Archive, RotateCcw, Eye, ArrowUpDown, ExternalLink, AlertTriangle, X,
} from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { Avatar } from '@/components/common/Avatar';
import { useToast } from '@/components/common/Toast';
import { crmApi, type CandidateCrmSummaryDto } from '@/services/hireflowApi';

export const TalentAcquisitionCRMPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [sourceFilter, setSourceFilter] = useState('ALL');
  const [sortDir, setSortDir] = useState<'DESC' | 'ASC'>('DESC');
  const [page, setPage] = useState(0);

  const [drawerCandidate, setDrawerCandidate] = useState<CandidateCrmSummaryDto | null>(null);
  const [confirmArchive, setConfirmArchive] = useState<{ cand: CandidateCrmSummaryDto; archive: boolean } | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [location, setLocation] = useState('');
  const [headline, setHeadline] = useState('');
  const [skills, setSkills] = useState('Java, Spring Boot, React, TypeScript');
  const [experienceYears, setExperienceYears] = useState(3);
  const [primarySource, setPrimarySource] = useState('CAREER_WEBSITE');
  const [availabilityStatus, setAvailabilityStatus] = useState('TWO_WEEKS');
  const [tagsRaw, setTagsRaw] = useState('enterprise, backend');

  const { data, isLoading, error } = useQuery({
    queryKey: ['phase19-crm-candidates', search, statusFilter, sourceFilter, sortDir, page],
    queryFn: () => crmApi.listCandidates({ search, status: statusFilter, source: sourceFilter, sortDir, page, size: 10 }),
  });

  const createMutation = useMutation({
    mutationFn: () => crmApi.createCandidate({
      fullName,
      email,
      phone,
      location,
      headline,
      skills,
      experienceYears,
      primarySource,
      availabilityStatus,
      tags: tagsRaw.split(',').map((t) => t.trim()).filter(Boolean),
    }),
    onSuccess: (created) => {
      toast({
        title: created.duplicateWarning ? 'Candidate created with duplicate phone notice' : `Added ${created.fullName} to CRM`,
        description: created.duplicateWarning,
        type: created.duplicateWarning ? 'info' : 'success',
      });
      setCreateOpen(false);
      setFullName('');
      setEmail('');
      setPhone('');
      queryClient.invalidateQueries({ queryKey: ['phase19-crm-candidates'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to create candidate';
      toast({ title: msg, type: 'error' });
    },
  });

  const archiveMutation = useMutation({
    mutationFn: ({ id, archive }: { id: number; archive: boolean }) =>
      archive ? crmApi.archiveCandidate(id) : crmApi.restoreCandidate(id),
    onSuccess: (updated) => {
      toast({ title: `${updated.fullName} status: ${updated.engagementStatus}`, type: 'success' });
      setConfirmArchive(null);
      queryClient.invalidateQueries({ queryKey: ['phase19-crm-candidates'] });
    },
  });

  const candidates = data?.content || [];
  const totalPages = data?.totalPages || 1;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Talent Acquisition CRM</h1>
          <p className="text-sm text-slate-500 mt-1">
            Centralized candidate profiles, normalized deduplication, recruiter ownership, and consent-aware engagement tracking.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => navigate('/crm/rediscovery')}>
            Rediscovery Engine
          </Button>
          <Button onClick={() => setCreateOpen(true)}>
            <Plus className="h-4 w-4" /> Add CRM Candidate
          </Button>
        </div>
      </div>

      {/* Filters, Search & Sort */}
      <Card>
        <CardContent className="p-4 flex flex-col lg:flex-row gap-3 items-center justify-between">
          <div className="relative w-full lg:max-w-sm">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(0); }}
              placeholder="Search name, email, skills, location..."
              className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={statusFilter}
              onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}
              className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-800 bg-white"
            >
              <option value="ALL">All Active Statuses</option>
              <option value="NEW">NEW</option>
              <option value="CONTACTED">CONTACTED</option>
              <option value="ENGAGED">ENGAGED</option>
              <option value="IN_PROCESS">IN_PROCESS</option>
              <option value="NURTURING">NURTURING</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
            <select
              value={sourceFilter}
              onChange={(e) => { setSourceFilter(e.target.value); setPage(0); }}
              className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-800 bg-white"
            >
              <option value="ALL">All Sources</option>
              <option value="CAREER_WEBSITE">CAREER_WEBSITE</option>
              <option value="EMPLOYEE_REFERRAL">EMPLOYEE_REFERRAL</option>
              <option value="RECRUITMENT_CAMPAIGN">RECRUITMENT_CAMPAIGN</option>
              <option value="JOB_BOARD">JOB_BOARD</option>
              <option value="UNIVERSITY_PLACEMENT">UNIVERSITY_PLACEMENT</option>
              <option value="DIRECT_APPLICATION">DIRECT_APPLICATION</option>
            </select>
            <Button
              size="sm"
              variant="outline"
              onClick={() => setSortDir((d) => (d === 'DESC' ? 'ASC' : 'DESC'))}
            >
              <ArrowUpDown className="h-3.5 w-3.5" /> {sortDir === 'DESC' ? 'Newest' : 'Oldest'}
            </Button>
          </div>
        </CardContent>
      </Card>

      {/* Candidate Table */}
      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Users className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Candidate Directory</h2>
          </div>
          <Badge variant="outline">{data?.totalElements || 0} profiles</Badge>
        </CardHeader>
        <CardContent className="p-0 overflow-x-auto">
          {isLoading ? (
            <div className="p-6 text-sm text-slate-500">Loading CRM profiles...</div>
          ) : error ? (
            <div className="p-6 text-sm text-red-600">Unable to load candidate profiles.</div>
          ) : candidates.length === 0 ? (
            <div className="p-10 text-center space-y-2">
              <Users className="h-10 w-10 text-slate-300 mx-auto" />
              <p className="text-sm font-semibold text-slate-900">No candidates found</p>
              <p className="text-xs text-slate-500">Add a candidate profile or adjust search filters.</p>
            </div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500 uppercase">
                  <th className="py-3 px-4">Candidate</th>
                  <th className="py-3 px-4">Skills & Experience</th>
                  <th className="py-3 px-4">Source & Recruiter</th>
                  <th className="py-3 px-4">Status & Indicator</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {candidates.map((c) => (
                  <tr key={c.id} className="hover:bg-slate-50/70">
                    <td className="py-3 px-4">
                      <div className="flex items-center gap-3">
                        <Avatar name={c.fullName} />
                        <div>
                          <button
                            onClick={() => navigate(`/crm/candidates/${c.id}`)}
                            className="font-semibold text-slate-900 hover:text-blue-600 text-left cursor-pointer"
                          >
                            {c.fullName}
                          </button>
                          <p className="text-xs text-slate-500">{c.email}{c.location ? ` • ${c.location}` : ''}</p>
                        </div>
                      </div>
                    </td>
                    <td className="py-3 px-4">
                      <p className="text-xs text-slate-800 font-medium truncate max-w-[220px]">{c.headline || 'No headline'}</p>
                      <p className="text-xs text-slate-500 truncate max-w-[220px]">{c.skills || '-'} ({c.experienceYears}y)</p>
                    </td>
                    <td className="py-3 px-4 text-xs">
                      <Badge variant="outline">{c.primarySource}</Badge>
                      <p className="text-slate-500 mt-1">{c.assignedRecruiterEmail || 'Unassigned'}</p>
                    </td>
                    <td className="py-3 px-4 text-xs">
                      <Badge variant={c.engagementStatus === 'ARCHIVED' ? 'default' : c.engagementStatus === 'ENGAGED' ? 'success' : 'primary'}>
                        {c.engagementStatus}
                      </Badge>
                      <p className="text-slate-500 mt-1">Engagement: {c.engagementScore}/100</p>
                    </td>
                    <td className="py-3 px-4 text-right whitespace-nowrap space-x-1">
                      <Button size="sm" variant="ghost" onClick={() => setDrawerCandidate(c)} title="Quick Drawer">
                        <Eye className="h-3.5 w-3.5" />
                      </Button>
                      <Button size="sm" variant="outline" onClick={() => navigate(`/crm/candidates/${c.id}`)}>
                        Profile
                      </Button>
                      {c.engagementStatus === 'ARCHIVED' ? (
                        <Button size="sm" variant="success" onClick={() => setConfirmArchive({ cand: c, archive: false })}>
                          <RotateCcw className="h-3.5 w-3.5" />
                        </Button>
                      ) : (
                        <Button size="sm" variant="ghost" onClick={() => setConfirmArchive({ cand: c, archive: true })} title="Archive">
                          <Archive className="h-3.5 w-3.5 text-slate-500" />
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </CardContent>
      </Card>

      {totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-slate-500">
          <span>Page {page + 1} of {totalPages}</span>
          <div className="flex gap-2">
            <Button size="sm" variant="outline" disabled={page <= 0} onClick={() => setPage((p) => p - 1)}>Previous</Button>
            <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
          </div>
        </div>
      )}

      {/* Quick Profile Drawer */}
      {drawerCandidate && (
        <div className="fixed inset-y-0 right-0 z-50 w-full max-w-md bg-white border-l border-slate-200 shadow-2xl p-6 overflow-y-auto space-y-5">
          <div className="flex items-start justify-between border-b border-slate-100 pb-4">
            <div className="flex items-center gap-3">
              <Avatar name={drawerCandidate.fullName} size="lg" />
              <div>
                <h3 className="text-lg font-bold text-slate-900">{drawerCandidate.fullName}</h3>
                <p className="text-xs text-slate-500">{drawerCandidate.email}</p>
              </div>
            </div>
            <button onClick={() => setDrawerCandidate(null)} className="p-1 rounded-lg hover:bg-slate-100 cursor-pointer">
              <X className="h-4 w-4 text-slate-500" />
            </button>
          </div>
          {drawerCandidate.duplicateWarning && (
            <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800 flex gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0" />
              <span>{drawerCandidate.duplicateWarning}</span>
            </div>
          )}
          <div className="space-y-3 text-xs">
            <div><span className="font-semibold text-slate-700">Headline:</span> {drawerCandidate.headline || '-'}</div>
            <div><span className="font-semibold text-slate-700">Skills:</span> {drawerCandidate.skills || '-'}</div>
            <div><span className="font-semibold text-slate-700">Availability:</span> {drawerCandidate.availabilityStatus} • Interest: {drawerCandidate.interestLevel}</div>
            <div><span className="font-semibold text-slate-700">Engagement Summary:</span> {drawerCandidate.engagementSummary}</div>
            <div className="flex flex-wrap gap-1.5 pt-1">
              {drawerCandidate.tags.map((t) => <Badge key={t} variant="primary">{t}</Badge>)}
            </div>
          </div>
          <Button className="w-full" onClick={() => { navigate(`/crm/candidates/${drawerCandidate.id}`); setDrawerCandidate(null); }}>
            <ExternalLink className="h-4 w-4" /> Open Full CRM Profile
          </Button>
        </div>
      )}

      {/* Create Candidate Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Add Candidate to CRM"
        description="Normalized email duplicate checks prevent duplicate CRM profiles."
      >
        <div className="space-y-3">
          <div className="grid grid-cols-2 gap-3">
            <input value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Full name *" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email *" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <input value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="Phone" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={location} onChange={(e) => setLocation(e.target.value)} placeholder="Location" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <input value={headline} onChange={(e) => setHeadline(e.target.value)} placeholder="Professional headline" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input value={skills} onChange={(e) => setSkills(e.target.value)} placeholder="Skills (comma-separated)" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <div className="grid grid-cols-3 gap-2">
            <input type="number" min={0} value={experienceYears} onChange={(e) => setExperienceYears(Number(e.target.value) || 0)} placeholder="Years" className="rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            <select value={primarySource} onChange={(e) => setPrimarySource(e.target.value)} className="rounded-xl border border-slate-200 px-2.5 py-2 text-xs">
              <option value="CAREER_WEBSITE">CAREER_WEBSITE</option>
              <option value="EMPLOYEE_REFERRAL">EMPLOYEE_REFERRAL</option>
              <option value="JOB_BOARD">JOB_BOARD</option>
              <option value="UNIVERSITY_PLACEMENT">UNIVERSITY_PLACEMENT</option>
              <option value="DIRECT_APPLICATION">DIRECT_APPLICATION</option>
            </select>
            <select value={availabilityStatus} onChange={(e) => setAvailabilityStatus(e.target.value)} className="rounded-xl border border-slate-200 px-2.5 py-2 text-xs">
              <option value="IMMEDIATE">IMMEDIATE</option>
              <option value="TWO_WEEKS">TWO_WEEKS</option>
              <option value="ONE_MONTH">ONE_MONTH</option>
              <option value="PASSIVE">PASSIVE</option>
            </select>
          </div>
          <input value={tagsRaw} onChange={(e) => setTagsRaw(e.target.value)} placeholder="Tags (comma-separated)" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs" />
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button onClick={() => createMutation.mutate()} disabled={!fullName.trim() || !email.trim() || createMutation.isPending}>
              Create Profile
            </Button>
          </div>
        </div>
      </Modal>

      {/* Archive / Restore Confirmation Modal */}
      <Modal
        open={Boolean(confirmArchive)}
        onClose={() => setConfirmArchive(null)}
        title={confirmArchive?.archive ? 'Archive Candidate Profile' : 'Restore Candidate Profile'}
        maxWidth="sm"
      >
        <div className="space-y-4">
          <p className="text-sm text-slate-600">
            Confirm {confirmArchive?.archive ? 'archiving' : 'restoring'} CRM record for{' '}
            <span className="font-semibold text-slate-900">{confirmArchive?.cand.fullName}</span>?
          </p>
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setConfirmArchive(null)}>Cancel</Button>
            <Button
              variant={confirmArchive?.archive ? 'danger' : 'success'}
              onClick={() => confirmArchive && archiveMutation.mutate({ id: confirmArchive.cand.id, archive: confirmArchive.archive })}
            >
              Confirm
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
