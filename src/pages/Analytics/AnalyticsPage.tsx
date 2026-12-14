import React from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { analyticsPhase6Api } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { BarChart3, Sparkles, TrendingUp, Filter, CheckCircle2 } from 'lucide-react';

export const AnalyticsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: kpis } = useQuery({
    queryKey: ['phase6-analytics-dashboard'],
    queryFn: analyticsPhase6Api.getDashboard,
  });

  const { data: funnel = [] } = useQuery({
    queryKey: ['phase6-funnel'],
    queryFn: analyticsPhase6Api.getFunnel,
  });

  const { data: forecasts = [] } = useQuery({
    queryKey: ['phase6-forecasts'],
    queryFn: analyticsPhase6Api.getForecasts,
  });

  const { data: recommendations = [] } = useQuery({
    queryKey: ['phase6-recommendations'],
    queryFn: analyticsPhase6Api.listRecommendations,
  });

  const genRecMutation = useMutation({
    mutationFn: analyticsPhase6Api.generateRecommendation,
    onSuccess: () => {
      toast({ title: 'Personalized AI recommendation generated', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase6-recommendations'] });
    },
  });

  const completeRecMutation = useMutation({
    mutationFn: (id: number) => analyticsPhase6Api.updateRecommendationStatus(id, 'COMPLETED'),
    onSuccess: () => {
      toast({ title: 'Recommendation marked complete', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase6-recommendations'] });
    },
  });

  const cards = [
    { label: 'Total Users', value: kpis?.totalUsers ?? 0 },
    { label: 'Total Interviews', value: kpis?.totalInterviews ?? 0 },
    { label: 'Completed Interviews', value: kpis?.completedInterviews ?? 0 },
    { label: 'Coding Submissions', value: kpis?.totalCodeSubmissions ?? 0 },
    { label: 'Total Assessments', value: kpis?.totalAssessments ?? 0 },
    { label: 'AI Summaries', value: kpis?.aiSummariesGenerated ?? 0 },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Advanced Analytics &amp; AI Recommendations</h1>
          <p className="text-sm text-slate-500 mt-1">
            Real-time SQL-aggregated platform KPIs, recruitment funnel, forecasts, and personalized learning plans
          </p>
        </div>
        <button
          onClick={() => genRecMutation.mutate()}
          disabled={genRecMutation.isPending}
          className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium flex items-center gap-2 self-start"
        >
          <Sparkles className="w-4 h-4" />
          {genRecMutation.isPending ? 'Generating...' : 'Generate AI Recommendation'}
        </button>
      </div>

      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4">
        {cards.map((c) => (
          <div key={c.label} className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm">
            <p className="text-xs text-slate-500 font-medium">{c.label}</p>
            <p className="text-2xl font-bold text-slate-900 mt-1">{c.value}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <Filter className="w-4 h-4 text-blue-600" /> Recruitment Funnel
          </div>
          <div className="space-y-3">
            {funnel.map((f: { stage: string; count: number }) => (
              <div key={f.stage} className="flex items-center justify-between p-3 rounded-lg bg-slate-50 border border-slate-200">
                <span className="text-sm font-medium text-slate-800">{f.stage}</span>
                <span className="text-sm font-bold text-blue-600">{f.count}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <TrendingUp className="w-4 h-4 text-blue-600" /> Operational Forecasts
          </div>
          <div className="space-y-3">
            {forecasts.map((fc: { metric: string; historicalCount: number; predictedCount: number; method: string; limitations: string }) => (
              <div key={fc.metric} className="p-3 rounded-lg bg-slate-50 border border-slate-200 space-y-1">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-semibold text-slate-900">{fc.metric}</span>
                  <span className="text-xs font-bold text-blue-600">
                    {fc.historicalCount} → {fc.predictedCount} (30d)
                  </span>
                </div>
                <p className="text-xs text-slate-500">{fc.method} • {fc.limitations}</p>
              </div>
            ))}
          </div>
        </div>
      </div>

      <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
        <div className="flex items-center gap-2 font-semibold text-slate-900">
          <BarChart3 className="w-4 h-4 text-blue-600" /> AI Personalized Learning Recommendations
        </div>
        {recommendations.length === 0 ? (
          <p className="text-sm text-slate-500">No recommendations yet. Click &quot;Generate AI Recommendation&quot; above.</p>
        ) : (
          <div className="space-y-3">
            {recommendations.map((rec: { id: number; title: string; reason: string; relatedSkill: string; difficulty: string; status: string }) => (
              <div key={rec.id} className="p-4 rounded-xl bg-slate-50 border border-slate-200 flex items-start justify-between gap-4">
                <div>
                  <h3 className="text-sm font-semibold text-slate-900">{rec.title}</h3>
                  <p className="text-xs text-slate-600 mt-1">{rec.reason}</p>
                  <span className="inline-block mt-2 text-[11px] px-2 py-0.5 rounded bg-blue-50 text-blue-700 font-medium">
                    {rec.relatedSkill} • {rec.difficulty} • {rec.status}
                  </span>
                </div>
                {rec.status !== 'COMPLETED' && (
                  <button
                    onClick={() => completeRecMutation.mutate(rec.id)}
                    className="px-3 py-1.5 rounded-lg bg-white border border-slate-300 hover:bg-slate-100 text-xs font-medium text-slate-800 flex items-center gap-1 shrink-0"
                  >
                    <CheckCircle2 className="w-3.5 h-3.5 text-green-600" /> Complete
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
