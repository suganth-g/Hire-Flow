import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Star, ClipboardCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { interviewsApi } from '@/services/hireflowApi';

export const FeedbackPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: interviews = [], isLoading } = useQuery({
    queryKey: ['feedback-interviews'],
    queryFn: () => interviewsApi.list(),
  });

  const [selectedInterviewId, setSelectedInterviewId] = useState<number | null>(null);
  const [rating, setRating] = useState(4);
  const [technicalScore, setTechnicalScore] = useState(4);
  const [communicationScore, setCommunicationScore] = useState(4);
  const [recommendation, setRecommendation] = useState('HIRE');
  const [comments, setComments] = useState('');

  const targetInterviewId = selectedInterviewId ?? interviews[0]?.id ?? null;

  const submitMutation = useMutation({
    mutationFn: () => {
      if (!targetInterviewId) throw new Error('Select an interview first');
      return interviewsApi.addFeedback(targetInterviewId, {
        rating,
        technicalScore,
        communicationScore,
        comments: comments || 'Structured evaluation submitted.',
        recommendation,
      });
    },
    onSuccess: () => {
      toast({ title: 'Evaluation submitted to database', type: 'success' });
      setComments('');
      queryClient.invalidateQueries({ queryKey: ['feedback-interviews'] });
    },
    onError: () => toast({ title: 'Unable to submit feedback', type: 'error' }),
  });

  const allFeedback = interviews.flatMap((i) =>
    (i.feedback || []).map((fb) => ({ ...fb, interviewTitle: i.title, roomId: i.roomId }))
  );

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Interview Feedback</h1>
        <p className="text-sm text-slate-500 mt-1">
          Submit structured candidate evaluations and review persisted interview scorecards.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Card className="lg:col-span-5">
          <CardHeader>
            <div className="flex items-center gap-2">
              <ClipboardCheck className="h-4 w-4 text-blue-600" />
              <h2 className="text-sm font-semibold text-slate-900">New Evaluation Scorecard</h2>
            </div>
          </CardHeader>
          <CardContent>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                submitMutation.mutate();
              }}
              className="space-y-4"
            >
              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">Interview</label>
                <select
                  value={targetInterviewId ?? ''}
                  onChange={(e) => setSelectedInterviewId(Number(e.target.value))}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
                >
                  {interviews.length === 0 ? (
                    <option value="">No scheduled interviews</option>
                  ) : (
                    interviews.map((i) => (
                      <option key={i.id} value={i.id}>
                        {i.title} ({i.roomId})
                      </option>
                    ))
                  )}
                </select>
              </div>

              {[
                { label: 'Overall Rating', value: rating, setter: setRating },
                { label: 'Technical Score', value: technicalScore, setter: setTechnicalScore },
                { label: 'Communication', value: communicationScore, setter: setCommunicationScore },
              ].map((metric) => (
                <div key={metric.label} className="flex items-center justify-between">
                  <span className="text-xs font-medium text-slate-700">{metric.label}</span>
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
                            n <= metric.value ? 'fill-amber-400 text-amber-400' : 'text-slate-300'
                          }`}
                        />
                      </button>
                    ))}
                  </div>
                </div>
              ))}

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">Recommendation</label>
                <select
                  value={recommendation}
                  onChange={(e) => setRecommendation(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
                >
                  <option value="STRONG_HIRE">Strong Hire</option>
                  <option value="HIRE">Hire</option>
                  <option value="HOLD">Hold</option>
                  <option value="REJECT">Reject</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">Comments</label>
                <textarea
                  rows={3}
                  required
                  value={comments}
                  onChange={(e) => setComments(e.target.value)}
                  placeholder="Key strengths, areas of concern, and hiring rationale..."
                  className="w-full rounded-xl border border-slate-300 bg-white p-3 text-xs text-slate-900"
                />
              </div>

              <Button type="submit" className="w-full" disabled={!targetInterviewId || submitMutation.isPending}>
                Submit Evaluation
              </Button>
            </form>
          </CardContent>
        </Card>

        <div className="lg:col-span-7 space-y-4">
          {isLoading ? (
            <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
          ) : allFeedback.length === 0 ? (
            <Card>
              <CardContent className="p-8 text-center text-sm text-slate-500">
                No interview feedback submitted yet.
              </CardContent>
            </Card>
          ) : (
            allFeedback.map((fb) => (
              <Card key={fb.id}>
                <CardContent className="p-5 space-y-2.5">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h3 className="text-base font-semibold text-slate-900">{fb.interviewTitle}</h3>
                      <p className="text-xs text-slate-500">
                        Evaluated by {fb.authorName} on {new Date(fb.createdAt).toLocaleDateString()}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-slate-900">{fb.rating}/5</span>
                      <Badge variant="primary">{fb.recommendation}</Badge>
                    </div>
                  </div>
                  <p className="text-xs text-slate-600 leading-relaxed">{fb.comments}</p>
                </CardContent>
              </Card>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
