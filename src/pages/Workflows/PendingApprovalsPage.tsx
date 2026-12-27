import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, XCircle, UserCheck, Clock, ShieldCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi, type ApprovalRequestDto } from '@/services/hireflowApi';

export const PendingApprovalsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [pendingOnly, setPendingOnly] = useState(true);
  const [rejectTarget, setRejectTarget] = useState<ApprovalRequestDto | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [delegateTarget, setDelegateTarget] = useState<ApprovalRequestDto | null>(null);
  const [delegateEmail, setDelegateEmail] = useState('');
  const [commentMap, setCommentMap] = useState<Record<number, string>>({});

  const { data: requests = [], isLoading } = useQuery({
    queryKey: ['phase18-approval-requests', pendingOnly],
    queryFn: () => workflowOpsApi.listApprovalRequests(pendingOnly),
  });

  const decideMutation = useMutation({
    mutationFn: ({ id, payload }: {
      id: number;
      payload: { decision: 'APPROVED' | 'REJECTED' | 'DELEGATED'; comments?: string; rejectionReason?: string; delegateToEmail?: string };
    }) => workflowOpsApi.decideApproval(id, payload),
    onSuccess: (updated) => {
      toast({ title: `Approval request #${updated.id} -> ${updated.status}`, type: 'success' });
      setRejectTarget(null);
      setRejectReason('');
      setDelegateTarget(null);
      setDelegateEmail('');
      queryClient.invalidateQueries({ queryKey: ['phase18-approval-requests'] });
      queryClient.invalidateQueries({ queryKey: ['phase18-executions'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Approval decision rejected';
      toast({ title: msg, type: 'error' });
    },
  });

  const statusVariant = (s: string) => {
    if (s === 'APPROVED') return 'success';
    if (s === 'REJECTED' || s === 'ESCALATED') return 'error';
    return 'warning';
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Pending Approvals Dashboard</h1>
          <p className="text-sm text-slate-500 mt-1">
            Review role-authorized multi-level hiring approvals, delegate cleanly within the tenant, and track audit history.
          </p>
        </div>
        <div className="flex gap-2">
          <Button size="sm" variant={pendingOnly ? 'primary' : 'outline'} onClick={() => setPendingOnly(true)}>
            Pending Queue
          </Button>
          <Button size="sm" variant={!pendingOnly ? 'primary' : 'outline'} onClick={() => setPendingOnly(false)}>
            All History
          </Button>
        </div>
      </div>

      {isLoading ? (
        <div className="h-40 rounded-2xl border border-slate-200 bg-white animate-pulse" />
      ) : requests.length === 0 ? (
        <Card>
          <CardContent className="p-10 text-center space-y-2">
            <ShieldCheck className="h-10 w-10 text-emerald-500 mx-auto" />
            <p className="text-sm font-semibold text-slate-900">No approval requests in queue</p>
            <p className="text-xs text-slate-500">All pending workflow approvals have been completed.</p>
          </CardContent>
        </Card>
      ) : (
        <div className="space-y-4">
          {requests.map((req) => {
            const isActionable = ['PENDING', 'IN_REVIEW', 'ESCALATED'].includes(req.status);
            return (
              <Card key={req.id}>
                <CardHeader>
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h3 className="text-base font-semibold text-slate-900">{req.title}</h3>
                      <Badge variant={statusVariant(req.status)}>{req.status}</Badge>
                      <Badge variant="outline">Level {req.currentLevel}/{req.totalLevels} • Role: {req.assignedRole}</Badge>
                    </div>
                    <p className="text-xs text-slate-500 mt-1">
                      Type: {req.approvalType} • Requested by {req.requestedByEmail}
                      {req.delegatedToEmail ? ` • Delegated to ${req.delegatedToEmail}` : ''}
                      {req.dueAt ? ` • Due ${new Date(req.dueAt).toLocaleString()}` : ''}
                    </p>
                  </div>
                </CardHeader>
                <CardContent className="space-y-4">
                  {req.description && <p className="text-xs text-slate-600">{req.description}</p>}

                  {isActionable && (
                    <div className="flex flex-col sm:flex-row gap-2 items-stretch sm:items-center">
                      <input
                        value={commentMap[req.id] || ''}
                        onChange={(e) => setCommentMap((prev) => ({ ...prev, [req.id]: e.target.value }))}
                        placeholder="Optional approval comment..."
                        className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900"
                      />
                      <div className="flex flex-wrap gap-2">
                        <Button
                          size="sm"
                          variant="success"
                          onClick={() => decideMutation.mutate({
                            id: req.id,
                            payload: { decision: 'APPROVED', comments: commentMap[req.id] || 'Approved' },
                          })}
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" /> Approve
                        </Button>
                        <Button size="sm" variant="outline" onClick={() => setDelegateTarget(req)}>
                          <UserCheck className="h-3.5 w-3.5" /> Delegate
                        </Button>
                        <Button size="sm" variant="danger" onClick={() => setRejectTarget(req)}>
                          <XCircle className="h-3.5 w-3.5" /> Reject
                        </Button>
                      </div>
                    </div>
                  )}

                  {req.decisions.length > 0 && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1.5">
                      <p className="text-xs font-semibold text-slate-700">Decision Audit Trail</p>
                      {req.decisions.map((d) => (
                        <div key={d.id} className="text-xs text-slate-600 flex items-center justify-between gap-2">
                          <span>
                            <Clock className="h-3 w-3 inline mr-1 text-slate-400" />
                            L{d.levelNumber} <span className="font-semibold text-slate-800">{d.decision}</span> by {d.actorEmail} ({d.actorRole})
                            {d.comments ? ` — "${d.comments}"` : ''}
                            {d.rejectionReason ? ` — Reason: ${d.rejectionReason}` : ''}
                          </span>
                          <span className="text-[11px] text-slate-400">{new Date(d.decidedAt).toLocaleString()}</span>
                        </div>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}

      {/* Reject Modal */}
      <Modal
        open={Boolean(rejectTarget)}
        onClose={() => setRejectTarget(null)}
        title="Reject Approval Request"
        description="Rejection reason is mandatory and recorded in the immutable audit trail."
        maxWidth="sm"
      >
        <div className="space-y-4">
          <textarea
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            rows={3}
            placeholder="Provide mandatory rejection reason..."
            className="w-full rounded-xl border border-slate-200 p-3 text-sm text-slate-900"
          />
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setRejectTarget(null)}>Cancel</Button>
            <Button
              variant="danger"
              disabled={!rejectReason.trim()}
              onClick={() => rejectTarget && decideMutation.mutate({
                id: rejectTarget.id,
                payload: { decision: 'REJECTED', rejectionReason: rejectReason },
              })}
            >
              Confirm Rejection
            </Button>
          </div>
        </div>
      </Modal>

      {/* Delegate Modal */}
      <Modal
        open={Boolean(delegateTarget)}
        onClose={() => setDelegateTarget(null)}
        title="Delegate Approval Authority"
        description="Delegate only to an active verified member within your organization."
        maxWidth="sm"
      >
        <div className="space-y-4">
          <input
            value={delegateEmail}
            onChange={(e) => setDelegateEmail(e.target.value)}
            placeholder="Colleague email in organization"
            className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
          />
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setDelegateTarget(null)}>Cancel</Button>
            <Button
              disabled={!delegateEmail.trim()}
              onClick={() => delegateTarget && decideMutation.mutate({
                id: delegateTarget.id,
                payload: { decision: 'DELEGATED', delegateToEmail: delegateEmail },
              })}
            >
              Confirm Delegation
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
