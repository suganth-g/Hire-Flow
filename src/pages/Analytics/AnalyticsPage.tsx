import React from 'react';
import { Download } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { interviewSuccessData, skillDistributionData } from '@/data/mockAnalytics';

const kpis = [
  { label: 'Candidate Conversion Rate', value: '18.4%' },
  { label: 'Hiring Success Rate', value: '68.0%' },
  { label: 'Avg. Hiring Time', value: '21 Days' },
  { label: 'Assessment Completion', value: '89.2%' },
];

export const AnalyticsPage: React.FC = () => {
  const { toast } = useToast();

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Recruitment Analytics</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Funnel conversion, round-wise pass rates, and candidate skill distribution.
          </p>
        </div>
        <Button
          variant="secondary"
          onClick={() =>
            toast({
              title: 'Exported Analytics CSV (Mock)',
              description: 'hireflow-analytics-2026.csv downloaded.',
              type: 'success',
            })
          }
        >
          <Download className="h-4 w-4" />
          Export Report
        </Button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {kpis.map((k) => (
          <Card key={k.label}>
            <CardContent className="p-4">
              <p className="text-xs text-[#9CA3AF]">{k.label}</p>
              <p className="text-2xl font-bold text-[#F9FAFB] mt-1">{k.value}</p>
            </CardContent>
          </Card>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-[#F9FAFB]">Round-wise Performance</span>
          </CardHeader>
          <CardContent className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={interviewSuccessData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#30363D" vertical={false} />
                <XAxis dataKey="round" stroke="#9CA3AF" fontSize={12} tickLine={false} axisLine={false} />
                <YAxis stroke="#9CA3AF" fontSize={12} tickLine={false} axisLine={false} unit="%" />
                <Tooltip
                  contentStyle={{
                    backgroundColor: '#161B22',
                    borderColor: '#30363D',
                    borderRadius: '8px',
                    color: '#F9FAFB',
                    fontSize: '12px',
                  }}
                />
                <Bar dataKey="passRate" fill="#6366F1" radius={[6, 6, 0, 0]} name="Pass Rate %" />
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-[#F9FAFB]">Candidate Skill Distribution</span>
          </CardHeader>
          <CardContent className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={skillDistributionData} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" stroke="#30363D" horizontal={false} />
                <XAxis type="number" stroke="#9CA3AF" fontSize={12} tickLine={false} axisLine={false} />
                <YAxis
                  dataKey="skill"
                  type="category"
                  stroke="#9CA3AF"
                  fontSize={11}
                  width={120}
                  tickLine={false}
                  axisLine={false}
                />
                <Tooltip
                  contentStyle={{
                    backgroundColor: '#161B22',
                    borderColor: '#30363D',
                    borderRadius: '8px',
                    color: '#F9FAFB',
                    fontSize: '12px',
                  }}
                />
                <Bar dataKey="candidates" fill="#22C55E" radius={[0, 6, 6, 0]} name="Candidates" />
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
