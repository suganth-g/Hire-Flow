import React from 'react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { mockCandidates } from '@/data/mockCandidates';
import type { CandidateStatus } from '@/types';

const stages: { title: string; statuses: CandidateStatus[]; color: string }[] = [
  { title: 'Applied', statuses: ['Applied'], color: 'border-t-[#6366F1]' },
  { title: 'Shortlisted', statuses: ['Shortlisted'], color: 'border-t-[#8B5CF6]' },
  { title: 'Assessment', statuses: ['Assessment Pending'], color: 'border-t-[#F59E0B]' },
  { title: 'Interview', statuses: ['Interview Scheduled'], color: 'border-t-[#3B82F6]' },
  { title: 'Selected', statuses: ['Selected'], color: 'border-t-[#22C55E]' },
];

export const PipelinePage: React.FC = () => {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Interview Pipeline</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Visual Kanban overview of candidates across hiring stages.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 xl:grid-cols-5 gap-4">
        {stages.map((stage) => {
          const items = mockCandidates.filter((c) => stage.statuses.includes(c.status));
          return (
            <Card key={stage.title} className={`border-t-2 ${stage.color}`}>
              <CardHeader className="py-3 px-4">
                <span className="text-xs font-semibold text-[#F9FAFB]">{stage.title}</span>
                <Badge variant="default">{items.length}</Badge>
              </CardHeader>
              <CardContent className="p-3 space-y-2.5">
                {items.map((c) => (
                  <div
                    key={c.id}
                    className="rounded-lg border border-[#30363D] bg-[#0D1117] p-3 space-y-2"
                  >
                    <div className="flex items-center gap-2">
                      <Avatar name={c.name} size="sm" />
                      <div className="min-w-0">
                        <p className="text-xs font-semibold text-[#F9FAFB] truncate">{c.name}</p>
                        <p className="text-[11px] text-[#9CA3AF] truncate">{c.role}</p>
                      </div>
                    </div>
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="text-[#22C55E] font-medium">{c.matchScore}% match</span>
                      <span className="text-[#9CA3AF]">{c.experienceYears}y exp</span>
                    </div>
                  </div>
                ))}
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
};
