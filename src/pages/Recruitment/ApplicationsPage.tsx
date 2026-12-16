import React from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { applicationsApi, enterpriseApi } from '@/services/hireflowApi';

export const ApplicationsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: applications = [], isLoading } = useQuery({
    queryKey: ['applications-list'],
    queryFn: () => applicationsApi.list(),
  });

  const { data: jobs = [] } = useQuery({
    queryKey: ['enterprise-jobs-for-apply'],
    queryFn: () => enterpriseApi.listJobs(1),
  });

  const applyMutation = useMutation({
    mutationFn: (jobId: number) => applicationsApi.apply(jobId, 'Submitted from HireFlow portal'),
    onSuccess: () => {
      toast({ title: 'Application submitted', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['applications-list'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to apply';
      toast({ title: msg, type: 'error' });
    },
  });

  const stageMutation = useMutation({
    mutationFn: ({ id, stage }: { id: number; stage: string }) => applicationsApi.updateStage(id, stage),
    onSuccess: () => {
      toast({ title: 'Application stage updated', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['applications-list'] });
    },
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Applications</h1>
        <p className="text-sm text-slate-500 mt-1">
          Track candidate job applications persisted in PostgreSQL and advance qualified applicants.
        </p>
      </div>

      {isLoading ? (
        <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
      ) : applications.length === 0 ? (
        <Card>
          <CardContent className="p-8 space-y-4">
            <p className="text-sm text-slate-500">
              No job applications recorded yet. Apply to an active job opening below to begin tracking in the pipeline.
            </p>
            {jobs.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {jobs.map((j: { id: number; title: string }) => (
                  <Button key={j.id} size="sm" onClick={() => applyMutation.mutate(j.id)}>
                    Apply: {j.title}
                  </Button>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-3">
          {applications.map((app) => (
            <Card key={app.id} className="hover:border-blue-300 transition-colors">
              <CardContent className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div className="flex items-center gap-3">
                  <Avatar name={app.candidateName} />
                  <div>
                    <p className="text-sm font-semibold text-slate-900">{app.candidateName}</p>
                    <p className="text-xs text-slate-500">
                      Applied for <span className="font-medium text-slate-800">{app.jobTitle}</span> •{' '}
                      {new Date(app.appliedAt).toLocaleDateString()}
                    </p>
                  </div>
                </div>
                <div className="flex items-center gap-2.5">
                  <Badge variant="primary">{app.stage}</Badge>
                  {app.stage === 'APPLIED' && (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => stageMutation.mutate({ id: app.id, stage: 'SHORTLISTED' })}
                    >
                      Shortlist
                    </Button>
                  )}
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
};
