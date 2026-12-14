import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Trophy } from 'lucide-react';
import { Card } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Avatar } from '@/components/common/Avatar';
import { codingApi } from '@/services/hireflowApi';

interface LeaderboardRow {
  userId: number;
  fullName: string;
  problemsSolved: number;
  acceptedSubmissions: number;
  accuracy: number;
  currentStreak: number;
  rating: number;
}

export const LeaderboardPage: React.FC = () => {
  const { data: ranked = [], isLoading } = useQuery<LeaderboardRow[]>({
    queryKey: ['coding-leaderboard'],
    queryFn: codingApi.getLeaderboard,
  });

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Coding Leaderboard</h1>
          <p className="text-sm text-slate-500 mt-1">
            Live server-calculated rankings across solved problems, accuracy, and coding streaks.
          </p>
        </div>
        <Badge variant="warning">
          <Trophy className="h-3.5 w-3.5" /> Global Rankings
        </Badge>
      </div>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          {isLoading ? (
            <div className="p-8 text-center text-sm text-slate-500">Loading leaderboard...</div>
          ) : ranked.length === 0 ? (
            <div className="p-8 text-center text-sm text-slate-500">
              No submissions recorded yet. Solve a problem in Coding Assessments to appear on the leaderboard.
            </div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="py-3.5 px-4">Rank</th>
                  <th className="py-3.5 px-4">Participant</th>
                  <th className="py-3.5 px-4">Solved</th>
                  <th className="py-3.5 px-4">Accuracy</th>
                  <th className="py-3.5 px-4">Streak</th>
                  <th className="py-3.5 px-4">Rating</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 text-sm">
                {ranked.map((entry, idx) => (
                  <tr key={entry.userId} className="hover:bg-slate-50">
                    <td className="py-3.5 px-4 font-bold text-slate-900">#{idx + 1}</td>
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-2.5">
                        <Avatar name={entry.fullName} size="sm" />
                        <span className="font-medium text-slate-900">{entry.fullName}</span>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-slate-700">{entry.problemsSolved}</td>
                    <td className="py-3.5 px-4 text-slate-700">{entry.accuracy}%</td>
                    <td className="py-3.5 px-4 text-slate-700">{entry.currentStreak}d</td>
                    <td className="py-3.5 px-4 font-semibold text-blue-600">{entry.rating}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </Card>
    </div>
  );
};
