import React from 'react';
import { FileBarChart, Download } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';

const reports = [
  { title: 'Q4 2026 Hiring Funnel Summary', date: '2026-12-01', format: 'PDF' },
  { title: 'Engineering Coding Assessment Benchmark', date: '2026-11-28', format: 'CSV' },
  { title: 'Interviewer Calibration & Scorecard Audit', date: '2026-11-20', format: 'PDF' },
];

export const ReportsPage: React.FC = () => {
  const { toast } = useToast();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Reports</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">Downloadable recruitment and assessment reports.</p>
      </div>

      <div className="space-y-3">
        {reports.map((r) => (
          <Card key={r.title}>
            <CardContent className="p-4 flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <FileBarChart className="h-5 w-5 text-[#6366F1]" />
                <div>
                  <p className="text-sm font-semibold text-[#F9FAFB]">{r.title}</p>
                  <p className="text-xs text-[#9CA3AF]">
                    Generated {r.date} • {r.format}
                  </p>
                </div>
              </div>
              <Button
                size="sm"
                variant="secondary"
                onClick={() =>
                  toast({
                    title: 'Report Downloaded (Mock)',
                    description: `${r.title} (${r.format})`,
                    type: 'success',
                  })
                }
              >
                <Download className="h-3.5 w-3.5" />
                Download
              </Button>
            </CardContent>
          </Card>
        ))}
      </div>
    </div>
  );
};
