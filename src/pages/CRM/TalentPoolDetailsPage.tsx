import React, { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, UserPlus, Trash2 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const TalentPoolDetailsPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const poolId = Number(id);
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [availabilityNote, setAvailabilityNote] = useState('Voluntary: Available in 2 weeks');
  const [interestStatus, setInterestStatus] = useState('HIGH');

  const { data: detail, isLoading } = useQuery({
    queryKey: ['phase19-pool-detail', poolId],
    queryFn: () => crmApi.getPoolDetail(poolId),
    enabled: Number.isFinite(poolId) && poolId > 0,
  });

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-for-pool'],
    queryFn: () => crmApi.listCandidates({ size: 50 }),
  });

  const assignMutation = useMutation({
    mutationFn: () => crmApi.assignPoolMembers(poolId, { candidateProfileIds: selectedIds, availabilityNote, interestStatus }),
    onSuccess: () => {
      toast({ title: 'Bulk assignment completed', type: 'success' });
      setSelectedIds([]);
      queryClient.invalidateQueries({ queryKey: ['phase19-pool-detail', poolId] });
      queryClient.invalidateQueries({ queryKey: ['phase19-pools'] });
    },
  });

  const removeMutation = useMutation({
    mutationFn: (candId: number) => crmApi.removePoolMember(poolId, candId),
    onSuccess: () => {
      toast({ title: 'Candidate removed from pool', type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase19-pool-detail', poolId] });
    },
  });

  if (isLoading || !detail) {
    return <div className="h-48 rounded-2xl border border-slate-200 bg-white animate-pulse" />;
  }

  const allCands = candidatesPage?.content || [];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Button size="sm" variant="outline" onClick={() => navigate('/crm/pools')}>
            <ArrowLeft className="h-4 w-4" /> Talent Pools
          </Button>
          <div>
            <h1 className="text-xl font-bold text-slate-900">{detail.pool.name}</h1>
            <p className="text-xs text-slate-500">
              Category: {detail.pool.category} • Visibility: {detail.pool.visibility} • Owner: {detail.pool.ownerEmail}
            </p>
          </div>
        </div>
        <Badge variant="primary">{detail.members.length} members</Badge>
      </div>

      {/* Bulk Assign Card */}
      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <UserPlus className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Bulk Candidate Assignment</h2>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <input value={availabilityNote} onChange={(e) => setAvailabilityNote(e.target.value)} placeholder="Voluntary availability note" className="rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            <select value={interestStatus} onChange={(e) => setInterestStatus(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
              <option value="HIGH">Interest: HIGH</option>
              <option value="WARM">Interest: WARM</option>
              <option value="EXPLORING">Interest: EXPLORING</option>
            </select>
          </div>
          <div className="flex flex-wrap gap-2 max-h-36 overflow-y-auto p-3 rounded-xl border border-slate-200 bg-slate-50">
            {allCands.length === 0 ? (
              <span className="text-xs text-slate-500">Create candidates in Talent CRM first.</span>
            ) : (
              allCands.map((c) => {
                const checked = selectedIds.includes(c.id);
                return (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => setSelectedIds((prev) => checked ? prev.filter((x) => x !== c.id) : [...prev, c.id])}
                    className={`px-3 py-1.5 rounded-lg text-xs border cursor-pointer ${
                      checked ? 'bg-blue-600 text-white border-blue-600' : 'bg-white text-slate-700 border-slate-200'
                    }`}
                  >
                    {c.fullName}
                  </button>
                );
              })
            )}
          </div>
          <Button size="sm" disabled={selectedIds.length === 0 || assignMutation.isPending} onClick={() => assignMutation.mutate()}>
            Assign Selected ({selectedIds.length})
          </Button>
        </CardContent>
      </Card>

      {/* Member List */}
      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Pool Members</h2>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {detail.members.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No candidates assigned to this pool yet.</p>
          ) : (
            detail.members.map((m) => (
              <div key={m.membershipId} className="p-4 flex items-center justify-between gap-3">
                <div>
                  <button onClick={() => navigate(`/crm/candidates/${m.candidateProfileId}`)} className="text-sm font-semibold text-slate-900 hover:text-blue-600 cursor-pointer">
                    {m.fullName}
                  </button>
                  <p className="text-xs text-slate-500">
                    {m.email} • {m.skills || '-'} • Interest: {m.interestStatus}
                    {m.availabilityNote ? ` • ${m.availabilityNote}` : ''}
                  </p>
                </div>
                <Button size="sm" variant="ghost" onClick={() => removeMutation.mutate(m.candidateProfileId)}>
                  <Trash2 className="h-4 w-4 text-red-500" />
                </Button>
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
