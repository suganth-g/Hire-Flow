import React, { useState } from 'react';
import { Star, ClipboardCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { mockFeedbacks } from '@/data/mockInterviews';
import type { InterviewFeedback, Recommendation } from '@/types';

const recVariant: Record<Recommendation, 'success' | 'primary' | 'warning' | 'error'> = {
  'Strong Hire': 'success',
  Hire: 'primary',
  Hold: 'warning',
  Reject: 'error',
};

export const FeedbackPage: React.FC = () => {
  const [feedbacks, setFeedbacks] = useState<InterviewFeedback[]>(mockFeedbacks);
  const [candidateName, setCandidateName] = useState('Elena Rostova');
  const [tech, setTech] = useState(4);
  const [problem, setProblem] = useState(5);
  const [comm, setComm] = useState(4);
  const [coding, setCoding] = useState(5);
  const [recommendation, setRecommendation] = useState<Recommendation>('Hire');
  const [comments, setComments] = useState('');
  const { toast } = useToast();

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const overall = Math.round(((tech + problem + comm + coding) / 20) * 100);
    const newFb: InterviewFeedback = {
      id: `fb-${Date.now()}`,
      interviewId: 'int-new',
      candidateName,
      role: 'Staff Backend Engineer',
      interviewerName: 'Alex Morgan',
      date: new Date().toISOString().split('T')[0],
      technicalKnowledge: tech,
      problemSolving: problem,
      communication: comm,
      codingPerformance: coding,
      overallScore: overall,
      recommendation,
      comments: comments || 'Solid technical performance and clear communication.',
    };
    setFeedbacks((prev) => [newFb, ...prev]);
    setComments('');
    toast({
      title: 'Evaluation Submitted',
      description: `Scorecard for ${candidateName} (${overall}/100 — ${recommendation}) saved.`,
      type: 'success',
    });
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Interview Feedback</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Submit structured candidate evaluations and review past scorecards.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Evaluation Form */}
        <Card className="lg:col-span-5">
          <CardHeader>
            <div className="flex items-center gap-2">
              <ClipboardCheck className="h-4 w-4 text-[#6366F1]" />
              <h2 className="text-sm font-semibold text-[#F9FAFB]">New Evaluation Scorecard</h2>
            </div>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Candidate</label>
                <input
                  value={candidateName}
                  onChange={(e) => setCandidateName(e.target.value)}
                  className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
                />
              </div>

              {[
                { label: 'Technical Knowledge', value: tech, setter: setTech },
                { label: 'Problem Solving', value: problem, setter: setProblem },
                { label: 'Communication', value: comm, setter: setComm },
                { label: 'Coding Performance', value: coding, setter: setCoding },
              ].map((metric) => (
                <div key={metric.label} className="flex items-center justify-between">
                  <span className="text-xs text-[#F9FAFB]">{metric.label}</span>
                  <div className="flex items-center gap-1">
                    {[1, 2, 3, 4, 5].map((n) => (
                      <button
                        key={n}
                        type="button"
                        onClick={() => metric.setter(n)}
                        className="p-0.5 cursor-pointer"
                      >
                        <Star
                          className={`h-4 w-4 ${
                            n <= metric.value ? 'fill-[#F59E0B] text-[#F59E0B]' : 'text-[#30363D]'
                          }`}
                        />
                      </button>
                    ))}
                  </div>
                </div>
              ))}

              <div>
                <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Recommendation</label>
                <select
                  value={recommendation}
                  onChange={(e) => setRecommendation(e.target.value as Recommendation)}
                  className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
                >
                  <option value="Strong Hire">Strong Hire</option>
                  <option value="Hire">Hire</option>
                  <option value="Hold">Hold</option>
                  <option value="Reject">Reject</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Comments</label>
                <textarea
                  rows={3}
                  value={comments}
                  onChange={(e) => setComments(e.target.value)}
                  placeholder="Key strengths, areas of concern, and hiring rationale..."
                  className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] p-3 text-xs text-[#F9FAFB] placeholder-[#9CA3AF] focus:border-[#6366F1] focus:outline-none"
                />
              </div>

              <Button type="submit" className="w-full">
                Submit Evaluation
              </Button>
            </form>
          </CardContent>
        </Card>

        {/* Recent Scorecards */}
        <div className="lg:col-span-7 space-y-4">
          {feedbacks.map((fb) => (
            <Card key={fb.id}>
              <CardContent className="p-5 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="text-base font-semibold text-[#F9FAFB]">{fb.candidateName}</h3>
                    <p className="text-xs text-[#9CA3AF]">
                      {fb.role} • Evaluated by {fb.interviewerName} on {fb.date}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-bold text-[#F9FAFB]">{fb.overallScore}/100</span>
                    <Badge variant={recVariant[fb.recommendation]}>{fb.recommendation}</Badge>
                  </div>
                </div>
                <p className="text-xs text-[#9CA3AF] leading-relaxed">{fb.comments}</p>
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </div>
  );
};
