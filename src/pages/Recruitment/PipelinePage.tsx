import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { applicationsApi } from '@/services/hireflowApi';

const stages = [
  { title: 'Applied', keys: ['APPLIED'], color: 'border-t-blue-600' },
  { title: 'Shortlisted', keys: ['SHORTLISTED'], color: 'border-t-indigo-600' },
  { title: 'Assessment', keys: ['ASSESSMENT'], color: 'border-t-amber-500' },
  { title: 'Interview', keys: ['INTERVIEW'], color: 'border-t-sky-600' },
  { title: 'Selected', keys: ['SELECTED', 'OFFER'], color: 'border-t-emerald-600' },
];

export const PipelinePage: React.FC = () => {
  const { data: applications = [] } = useQuery({
    queryKey: ['pipeline-applications'],
    queryFn: () => applicationsApi.list(),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Interview Pipeline</h1>
        <p className="text-sm text-slate-500 mt-1">
          Visual ATS Kanban board backed by PostgreSQL candidate application stages.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 xl:grid-cols-5 gap-4">
        {stages.map((stage) => {
          const items = applications.filter((a) => stage.keys.includes(a.stage));
          return (
            <Card key={stage.title} className={`border-t-2 ${stage.color}`}>
              <CardHeader className="py-3 px-4">
                <span className="text-xs font-semibold text-slate-900">{stage.title}</span>
                <Badge variant="default">{items.length}</Badge>
              </CardHeader>
              <CardContent className="p-3 space-y-2.5">
                {items.length === 0 ? (
                  <p className="text-[11px] text-slate-400 text-center py-4">No candidates in stage</p>
                ) : (
                  items.map((c) => (
                    <div
                      key={c.id}
                      className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1.5"
                    >
                      <div className="flex items-center gap-2">
                        <Avatar name={c.candidateName} size="sm" />
                        <div className="min-w-0">
                          <p className="text-xs font-semibold text-slate-900 truncate">{c.candidateName}</p>
                          <p className="text-[11px] text-slate-500 truncate">{c.jobTitle}</p>
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
};
