import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Target, CheckCircle2 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { analyticsPhase6Api, codingApi, usersApi } from '@/services/hireflowApi';

export const SkillGapAnalysisPage: React.FC = () => {
  const { data: profile } = useQuery({
    queryKey: ['user-profile'],
    queryFn: usersApi.getMe,
  });

  const { data: codingStats } = useQuery({
    queryKey: ['coding-analytics'],
    queryFn: codingApi.getAnalytics,
  });

  const { data: recommendations = [] } = useQuery({
    queryKey: ['phase6-recommendations'],
    queryFn: analyticsPhase6Api.listRecommendations,
  });

  const profileSkills = (profile?.technicalSkills || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Skill Gap Analysis</h1>
        <p className="text-sm text-slate-500 mt-1">
          Compare recorded skills and coding telemetry against personalized improvement recommendations.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-slate-900">Recorded Profile Skills</span>
            <CheckCircle2 className="h-4 w-4 text-emerald-600" />
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {profileSkills.length === 0 ? (
              <p className="text-xs text-slate-500">Add technical skills in Settings to populate your skill inventory.</p>
            ) : (
              profileSkills.map((s) => (
                <Badge key={s} variant="success">{s}</Badge>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-slate-900">Coding Telemetry Summary</span>
            <Target className="h-4 w-4 text-blue-600" />
          </CardHeader>
          <CardContent className="space-y-2 text-xs text-slate-600">
            <p>Problems Solved: <strong className="text-slate-900">{codingStats?.problemsSolved ?? 0}</strong></p>
            <p>Total Submissions: <strong className="text-slate-900">{codingStats?.totalSubmissions ?? 0}</strong></p>
            <p>Acceptance Rate: <strong className="text-slate-900">{codingStats?.acceptanceRate ?? 0}%</strong></p>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <span className="text-sm font-semibold text-slate-900">AI Decision-Support Recommendations</span>
        </CardHeader>
        <CardContent className="space-y-2 text-xs text-slate-600">
          {recommendations.length === 0 ? (
            <p>No personalized recommendations generated yet. Generate one from the Analytics dashboard.</p>
          ) : (
            recommendations.map((rec: { id: number; title: string; reason: string }) => (
              <p key={rec.id}>• <strong className="text-slate-900">{rec.title}:</strong> {rec.reason}</p>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
