import React, { useState, useMemo } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Search, Mail, CheckCircle, XCircle, Calendar } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Avatar } from '@/components/common/Avatar';
import { EmptyState } from '@/components/common/EmptyState';
import { useToast } from '@/components/common/Toast';
import { applicationsApi } from '@/services/hireflowApi';

const allStages = ['APPLIED', 'SHORTLISTED', 'ASSESSMENT', 'INTERVIEW', 'SELECTED', 'REJECTED', 'ON_HOLD'];

export const CandidatesPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [stageFilter, setStageFilter] = useState('ALL');

  const { data: applications = [], isLoading } = useQuery({
    queryKey: ['candidates-applications'],
    queryFn: () => applicationsApi.list(),
  });

  const stageMutation = useMutation({
    mutationFn: ({ id, stage }: { id: number; stage: string }) => applicationsApi.updateStage(id, stage),
    onSuccess: (res) => {
      toast({ title: `Candidate stage updated to ${res.stage}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['candidates-applications'] });
    },
    onError: () => toast({ title: 'Only recruiters or hiring managers can update stages', type: 'error' }),
  });

  const filtered = useMemo(() => {
    return applications.filter((a) => {
      const q = search.toLowerCase();
      const matchesSearch =
        !q ||
        a.candidateName.toLowerCase().includes(q) ||
        a.jobTitle.toLowerCase().includes(q) ||
        (a.skills || '').toLowerCase().includes(q);
      const matchesStage = stageFilter === 'ALL' || a.stage === stageFilter;
      return matchesSearch && matchesStage;
    });
  }, [applications, search, stageFilter]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Recruitment</p>
          <div className="flex items-center gap-3 mt-1">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidates</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-700">
              {filtered.length}
            </span>
          </div>
        </div>
        <Button variant="outline" size="sm" onClick={() => navigate('/pipeline')}>
          Pipeline View
        </Button>
      </div>

      <Card>
        <CardContent className="p-4 grid grid-cols-1 md:grid-cols-3 gap-3">
          <div className="relative md:col-span-2">
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by candidate name, job title, or skill..."
              className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-10 pr-3 py-2 text-sm text-slate-900"
            />
          </div>
          <select
            value={stageFilter}
            onChange={(e) => setStageFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700"
          >
            <option value="ALL">All Stages</option>
            {allStages.map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </CardContent>
      </Card>

      {isLoading ? (
        <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
      ) : filtered.length === 0 ? (
        <EmptyState
          title="No candidate applications found"
          description="Candidates appear here once applications are submitted to organization job postings."
          actionLabel="View Applications"
          onAction={() => navigate('/applications')}
        />
      ) : (
        <Card className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="py-3.5 px-5">Candidate</th>
                  <th className="py-3.5 px-4">Position</th>
                  <th className="py-3.5 px-4">Stage</th>
                  <th className="py-3.5 px-4">Applied</th>
                  <th className="py-3.5 px-5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {filtered.map((c) => (
                  <tr key={c.id} className="hover:bg-slate-50/80">
                    <td className="py-3.5 px-5">
                      <div className="flex items-center gap-3">
                        <Avatar name={c.candidateName} size="sm" />
                        <div>
                          <p className="font-semibold text-slate-900">{c.candidateName}</p>
                          <p className="text-xs text-slate-500 flex items-center gap-1">
                            <Mail className="w-3 h-3" /> {c.candidateEmail}
                          </p>
                        </div>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-xs font-medium text-slate-700">{c.jobTitle}</td>
                    <td className="py-3.5 px-4">
                      <Badge variant={c.stage === 'REJECTED' ? 'error' : c.stage === 'SELECTED' ? 'success' : 'primary'}>
                        {c.stage}
                      </Badge>
                    </td>
                    <td className="py-3.5 px-4 text-xs text-slate-500">
                      {new Date(c.appliedAt).toLocaleDateString()}
                    </td>
                    <td className="py-3.5 px-5 text-right space-x-2">
                      <Button
                        size="sm"
                        variant="success"
                        onClick={() => stageMutation.mutate({ id: c.id, stage: 'SHORTLISTED' })}
                      >
                        <CheckCircle className="w-3.5 h-3.5" /> Shortlist
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => navigate('/live-interviews')}
                      >
                        <Calendar className="w-3.5 h-3.5" /> Interview
                      </Button>
                      <Button
                        size="sm"
                        variant="danger"
                        onClick={() => stageMutation.mutate({ id: c.id, stage: 'REJECTED' })}
                      >
                        <XCircle className="w-3.5 h-3.5" /> Reject
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}
    </div>
  );
};
