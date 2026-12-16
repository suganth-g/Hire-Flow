import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { CheckCircle2, Clock, Cpu } from 'lucide-react';
import { Card } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { codingApi, type CodeSubmissionResult } from '@/services/hireflowApi';

export const PassedProgramsPage: React.FC = () => {
  const { data: submissions = [], isLoading } = useQuery<CodeSubmissionResult[]>({
    queryKey: ['coding-submissions'],
    queryFn: codingApi.getSubmissions,
  });

  const passedSubmissions = submissions.filter((s) => s.verdict === 'ACCEPTED');

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Passed Programs</h1>
          <p className="text-sm text-slate-500 mt-1">
            Verified submissions that passed all assessment test cases in PostgreSQL.
          </p>
        </div>
        <Badge variant="success">
          <CheckCircle2 className="h-3.5 w-3.5" />
          {passedSubmissions.length} Passed Submissions
        </Badge>
      </div>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          {isLoading ? (
            <div className="p-8 text-center text-sm text-slate-500">Loading submissions...</div>
          ) : passedSubmissions.length === 0 ? (
            <div className="p-8 text-center text-sm text-slate-500">
              No ACCEPTED submissions yet. Solve a problem in the Coding Workspace to track verified solutions here.
            </div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="py-3.5 px-4">Problem</th>
                  <th className="py-3.5 px-4">Language</th>
                  <th className="py-3.5 px-4">Submitted</th>
                  <th className="py-3.5 px-4">Test Cases</th>
                  <th className="py-3.5 px-4">Runtime</th>
                  <th className="py-3.5 px-4">Memory</th>
                  <th className="py-3.5 px-4">Score</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {passedSubmissions.map((sub) => (
                  <tr key={sub.id} className="hover:bg-slate-50">
                    <td className="py-3.5 px-4 font-medium text-slate-900">{sub.problemTitle}</td>
                    <td className="py-3.5 px-4">
                      <Badge variant="primary">{sub.languageName}</Badge>
                    </td>
                    <td className="py-3.5 px-4 text-xs text-slate-500">
                      {new Date(sub.createdAt).toLocaleDateString()}
                    </td>
                    <td className="py-3.5 px-4 text-xs font-semibold text-emerald-600">
                      {sub.passedCases}/{sub.totalCases}
                    </td>
                    <td className="py-3.5 px-4 text-xs text-slate-600">
                      <span className="inline-flex items-center gap-1">
                        <Clock className="h-3 w-3 text-blue-600" /> {sub.executionTimeMs} ms
                      </span>
                    </td>
                    <td className="py-3.5 px-4 text-xs text-slate-600">
                      <span className="inline-flex items-center gap-1">
                        <Cpu className="h-3 w-3 text-indigo-600" /> {sub.memoryUsedKb} KB
                      </span>
                    </td>
                    <td className="py-3.5 px-4 font-semibold text-blue-600">{sub.score}</td>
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
