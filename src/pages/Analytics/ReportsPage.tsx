import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { FileBarChart, Download } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { analyticsPhase6Api } from '@/services/hireflowApi';

export const ReportsPage: React.FC = () => {
  const { toast } = useToast();

  const { data: kpis } = useQuery({
    queryKey: ['reports-kpis'],
    queryFn: analyticsPhase6Api.getDashboard,
  });

  const { data: funnel = [] } = useQuery({
    queryKey: ['reports-funnel'],
    queryFn: analyticsPhase6Api.getFunnel,
  });

  const downloadCsv = (title: string, rows: Array<[string, string | number]>) => {
    const csv = ['Metric,Value', ...rows.map(([k, v]) => `"${k}","${v}"`)].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${title.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.csv`;
    a.click();
    URL.revokeObjectURL(url);
    toast({ title: 'Report CSV downloaded', description: title, type: 'success' });
  };

  const reports = [
    {
      title: 'Platform KPI & Recruitment Summary',
      subtitle: 'Live database metrics exported as CSV',
      rows: [
        ['Total Users', kpis?.totalUsers ?? 0],
        ['Total Interviews', kpis?.totalInterviews ?? 0],
        ['Completed Interviews', kpis?.completedInterviews ?? 0],
        ['Upcoming Interviews', kpis?.upcomingInterviews ?? 0],
        ['Total Assessments', kpis?.totalAssessments ?? 0],
        ['Code Submissions', kpis?.totalCodeSubmissions ?? 0],
        ['AI Summaries Generated', kpis?.aiSummariesGenerated ?? 0],
      ] as Array<[string, string | number]>,
    },
    {
      title: 'Candidate Funnel Snapshot',
      subtitle: 'Stage counts from registered users through AI evaluation',
      rows: funnel.map((f: { stage: string; count: number }) => [f.stage, f.count]) as Array<[string, string | number]>,
    },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Reports &amp; Exports</h1>
        <p className="text-sm text-slate-500 mt-1">
          Download real-time recruitment and coding assessment metrics in CSV format.
        </p>
      </div>

      <div className="space-y-3">
        {reports.map((r) => (
          <Card key={r.title}>
            <CardContent className="p-4 flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <FileBarChart className="h-5 w-5 text-blue-600" />
                <div>
                  <p className="text-sm font-semibold text-slate-900">{r.title}</p>
                  <p className="text-xs text-slate-500">{r.subtitle}</p>
                </div>
              </div>
              <Button
                size="sm"
                variant="secondary"
                onClick={() => downloadCsv(r.title, r.rows)}
              >
                <Download className="h-3.5 w-3.5" />
                Export CSV
              </Button>
            </CardContent>
          </Card>
        ))}
      </div>
    </div>
  );
};
