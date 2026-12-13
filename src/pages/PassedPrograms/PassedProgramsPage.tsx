import React, { useState } from 'react';
import { Code, CheckCircle2, Clock, Cpu } from 'lucide-react';
import { Card } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { mockSubmissions } from '@/data/mockAssessments';
import type { CodingSubmission } from '@/types';

export const PassedProgramsPage: React.FC = () => {
  const [selectedSubmission, setSelectedSubmission] = useState<CodingSubmission | null>(null);
  const passedSubmissions = mockSubmissions.filter((s) => s.status === 'Passed');

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Passed Programs</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Verified candidate submissions that passed all assessment test cases.
          </p>
        </div>
        <Badge variant="success">
          <CheckCircle2 className="h-3.5 w-3.5" />
          {passedSubmissions.length} Passed Submissions
        </Badge>
      </div>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-[#30363D] bg-[#0D1117]/60 text-[11px] font-semibold uppercase tracking-wider text-[#9CA3AF]">
                <th className="py-3.5 px-4">Candidate</th>
                <th className="py-3.5 px-4">Problem</th>
                <th className="py-3.5 px-4">Language</th>
                <th className="py-3.5 px-4">Submitted</th>
                <th className="py-3.5 px-4">Test Cases</th>
                <th className="py-3.5 px-4">Runtime</th>
                <th className="py-3.5 px-4">Memory</th>
                <th className="py-3.5 px-4 text-right">Source Code</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#30363D]/70 text-sm">
              {passedSubmissions.map((sub) => (
                <tr key={sub.id} className="hover:bg-[#1F2937]/40">
                  <td className="py-3.5 px-4 font-medium text-[#F9FAFB]">{sub.candidateName}</td>
                  <td className="py-3.5 px-4 text-xs text-[#F9FAFB]">{sub.problemTitle}</td>
                  <td className="py-3.5 px-4">
                    <Badge variant="primary">{sub.language}</Badge>
                  </td>
                  <td className="py-3.5 px-4 text-xs text-[#9CA3AF]">{sub.submittedAt}</td>
                  <td className="py-3.5 px-4 text-xs font-semibold text-[#22C55E]">
                    {sub.testCasesPassed}/{sub.totalTestCases}
                  </td>
                  <td className="py-3.5 px-4 text-xs text-[#9CA3AF]">
                    <span className="inline-flex items-center gap-1">
                      <Clock className="h-3 w-3 text-[#6366F1]" /> {sub.executionTimeMs} ms
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-xs text-[#9CA3AF]">
                    <span className="inline-flex items-center gap-1">
                      <Cpu className="h-3 w-3 text-[#8B5CF6]" /> {sub.memoryMb} MB
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => setSelectedSubmission(sub)}
                    >
                      <Code className="h-3.5 w-3.5" />
                      View Code
                    </Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      <Modal
        open={!!selectedSubmission}
        onClose={() => setSelectedSubmission(null)}
        title={selectedSubmission ? `${selectedSubmission.candidateName} — ${selectedSubmission.problemTitle}` : ''}
        description={selectedSubmission ? `${selectedSubmission.language} • ${selectedSubmission.executionTimeMs}ms • ${selectedSubmission.memoryMb}MB` : ''}
        maxWidth="xl"
      >
        {selectedSubmission && (
          <pre className="rounded-lg border border-[#30363D] bg-[#0D1117] p-4 font-mono text-xs text-[#F9FAFB] overflow-x-auto leading-relaxed">
            {selectedSubmission.sourceCode}
          </pre>
        )}
      </Modal>
    </div>
  );
};
