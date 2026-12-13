import React from 'react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { mockCandidates } from '@/data/mockCandidates';

export const ApplicationsPage: React.FC = () => {
  const { toast } = useToast();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Applications</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Track incoming job applications and AI match scores across all openings.
        </p>
      </div>

      <div className="grid grid-cols-1 gap-3">
        {mockCandidates.map((c) => (
          <Card key={c.id} className="hover:border-[#6366F1]/40 transition-colors">
            <CardContent className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <Avatar name={c.name} />
                <div>
                  <p className="text-sm font-semibold text-[#F9FAFB]">{c.name}</p>
                  <p className="text-xs text-[#9CA3AF]">
                    Applied for <span className="text-[#F9FAFB]">{c.appliedJobTitle}</span> • {c.appliedDate}
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-3">
                <Badge variant="success">{c.matchScore}% AI Match</Badge>
                <Badge variant="primary">{c.status}</Badge>
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() =>
                    toast({
                      title: 'Application Reviewed',
                      description: `Marked ${c.name}'s application as reviewed.`,
                      type: 'info',
                    })
                  }
                >
                  Review
                </Button>
              </div>
            </CardContent>
          </Card>
        ))}
      </div>
    </div>
  );
};
