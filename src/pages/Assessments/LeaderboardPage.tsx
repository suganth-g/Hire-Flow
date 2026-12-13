import React from 'react';
import { Trophy } from 'lucide-react';
import { Card } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { mockCandidates } from '@/data/mockCandidates';

export const LeaderboardPage: React.FC = () => {
  const ranked = [...mockCandidates]
    .filter((c) => c.assessmentScore !== undefined)
    .sort((a, b) => (b.assessmentScore ?? 0) - (a.assessmentScore ?? 0));

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Coding Leaderboard</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Top-scoring candidates across company coding assessments and competitions.
          </p>
        </div>
        <Badge variant="warning">
          <Trophy className="h-3.5 w-3.5" /> Q4 Challenge
        </Badge>
      </div>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-[#30363D] bg-[#0D1117]/60 text-[11px] font-semibold uppercase tracking-wider text-[#9CA3AF]">
                <th className="py-3.5 px-4">Rank</th>
                <th className="py-3.5 px-4">Candidate</th>
                <th className="py-3.5 px-4">Role</th>
                <th className="py-3.5 px-4">Score</th>
                <th className="py-3.5 px-4">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#30363D]/70 text-sm">
              {ranked.map((c, idx) => (
                <tr key={c.id} className="hover:bg-[#1F2937]/40">
                  <td className="py-3.5 px-4 font-bold text-[#F9FAFB]">#{idx + 1}</td>
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-2.5">
                      <Avatar name={c.name} size="sm" />
                      <span className="font-medium text-[#F9FAFB]">{c.name}</span>
                    </div>
                  </td>
                  <td className="py-3.5 px-4 text-xs text-[#9CA3AF]">{c.role}</td>
                  <td className="py-3.5 px-4 font-semibold text-[#22C55E]">{c.assessmentScore}/100</td>
                  <td className="py-3.5 px-4">
                    <Badge variant="primary">{c.status}</Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  );
};
