import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { assessmentsApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Search, Play, History, Code2, CheckCircle2, Clock } from 'lucide-react';

const LANGUAGES = ['Java', 'Python', 'C', 'C++', 'JavaScript'];

export const CodingAssessmentsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('ALL');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [language, setLanguage] = useState('Java');
  const [sourceCode, setSourceCode] = useState(
    'public class Solution {\n    public int[] twoSum(int[] nums, int target) {\n        return new int[]{0, 1};\n    }\n}'
  );
  const [activeTab, setActiveTab] = useState<'solve' | 'history'>('solve');

  const { data: assessments = [], isLoading } = useQuery({
    queryKey: ['assessments', difficulty, search],
    queryFn: () => assessmentsApi.list({ difficulty, search }),
  });

  const activeAssessmentId = selectedId ?? assessments[0]?.id ?? null;

  const { data: detail } = useQuery({
    queryKey: ['assessment-detail', activeAssessmentId],
    queryFn: () => assessmentsApi.getById(activeAssessmentId!),
    enabled: !!activeAssessmentId,
  });

  const { data: history = [] } = useQuery({
    queryKey: ['submission-history'],
    queryFn: assessmentsApi.getHistory,
  });

  const submitMutation = useMutation({
    mutationFn: () => {
      const q = detail?.questions?.[0];
      if (!activeAssessmentId || !q) {
        throw new Error('No question selected');
      }
      return assessmentsApi.submitCode(activeAssessmentId, {
        questionId: q.id,
        language,
        sourceCode,
        timeSpentSeconds: 90,
      });
    },
    onSuccess: (res) => {
      toast({ title: `Submitted! Score: ${res.score} (${res.passedCases}/${res.totalCases} passed)`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['submission-history'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      setActiveTab('history');
    },
    onError: () => {
      toast({ title: 'Submission failed. Please check your code and try again.', type: 'error' });
    },
  });

  const activeQuestion = detail?.questions?.[0];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-zinc-100">Coding Assessments</h1>
          <p className="text-sm text-zinc-400 mt-1">
            Solve algorithmic challenges, run isolated evaluations, and track your submission history
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={() => setActiveTab('solve')}
            className={`px-3.5 py-2 rounded-lg text-sm font-medium flex items-center gap-2 transition-colors ${
              activeTab === 'solve'
                ? 'bg-indigo-600 text-white'
                : 'bg-zinc-900 text-zinc-400 border border-zinc-800 hover:text-zinc-200'
            }`}
          >
            <Code2 className="w-4 h-4" /> Workspace
          </button>
          <button
            onClick={() => setActiveTab('history')}
            className={`px-3.5 py-2 rounded-lg text-sm font-medium flex items-center gap-2 transition-colors ${
              activeTab === 'history'
                ? 'bg-indigo-600 text-white'
                : 'bg-zinc-900 text-zinc-400 border border-zinc-800 hover:text-zinc-200'
            }`}
          >
            <History className="w-4 h-4" /> Submissions ({history.length})
          </button>
        </div>
      </div>

      {activeTab === 'solve' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left: Assessment List */}
          <div className="lg:col-span-4 space-y-4">
            <div className="p-4 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-3">
              <div className="relative">
                <Search className="w-4 h-4 text-zinc-500 absolute left-3 top-3" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search assessments..."
                  className="w-full pl-9 pr-3 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100 focus:outline-none focus:border-indigo-500"
                />
              </div>
              <select
                value={difficulty}
                onChange={(e) => setDifficulty(e.target.value)}
                className="w-full px-3 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100 focus:outline-none focus:border-indigo-500"
              >
                <option value="ALL">All Difficulties</option>
                <option value="EASY">Easy</option>
                <option value="MEDIUM">Medium</option>
                <option value="HARD">Hard</option>
              </select>
            </div>

            <div className="space-y-2.5">
              {isLoading ? (
                <div className="h-32 rounded-xl bg-zinc-900/60 border border-zinc-800 animate-pulse" />
              ) : (
                assessments.map((a) => (
                  <button
                    key={a.id}
                    onClick={() => setSelectedId(a.id)}
                    className={`w-full text-left p-4 rounded-xl border transition-colors ${
                      activeAssessmentId === a.id
                        ? 'bg-indigo-500/10 border-indigo-500/40'
                        : 'bg-zinc-900/70 border-zinc-800 hover:border-zinc-700'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <h3 className="font-semibold text-zinc-100 text-sm">{a.title}</h3>
                      <span className="text-xs px-2 py-0.5 rounded bg-zinc-800 text-zinc-300">
                        {a.difficulty}
                      </span>
                    </div>
                    <p className="text-xs text-zinc-400 mt-1 line-clamp-2">{a.description}</p>
                    <div className="flex items-center gap-3 mt-2 text-xs text-zinc-500">
                      <span>{a.topic}</span>
                      <span className="flex items-center gap-1">
                        <Clock className="w-3 h-3" /> {a.durationMinutes}m
                      </span>
                    </div>
                  </button>
                ))
              )}
            </div>
          </div>

          {/* Right: Question & Code Editor */}
          <div className="lg:col-span-8 space-y-4">
            {detail && activeQuestion ? (
              <>
                <div className="p-6 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-4">
                  <div className="flex items-center justify-between">
                    <h2 className="text-lg font-bold text-zinc-100">{activeQuestion.title}</h2>
                    <span className="text-xs px-2.5 py-1 rounded-full bg-indigo-500/10 text-indigo-400 border border-indigo-500/20">
                      {activeQuestion.points} pts
                    </span>
                  </div>
                  <p className="text-sm text-zinc-300 leading-relaxed">{activeQuestion.description}</p>
                  {activeQuestion.inputExample && (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                      <div className="p-3 rounded-lg bg-zinc-950 border border-zinc-800">
                        <span className="text-zinc-500 block mb-1">Example Input</span>
                        <code className="text-zinc-200">{activeQuestion.inputExample}</code>
                      </div>
                      <div className="p-3 rounded-lg bg-zinc-950 border border-zinc-800">
                        <span className="text-zinc-500 block mb-1">Example Output</span>
                        <code className="text-emerald-400">{activeQuestion.outputExample}</code>
                      </div>
                    </div>
                  )}
                </div>

                <div className="p-4 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-3">
                  <div className="flex items-center justify-between">
                    <select
                      value={language}
                      onChange={(e) => setLanguage(e.target.value)}
                      className="px-3 py-1.5 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
                    >
                      {LANGUAGES.map((lang) => (
                        <option key={lang} value={lang}>
                          {lang}
                        </option>
                      ))}
                    </select>
                    <button
                      onClick={() => submitMutation.mutate()}
                      disabled={submitMutation.isPending}
                      className="px-4 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-sm font-medium text-white flex items-center gap-2"
                    >
                      <Play className="w-4 h-4" />
                      {submitMutation.isPending ? 'Evaluating...' : 'Submit Solution'}
                    </button>
                  </div>
                  <textarea
                    value={sourceCode}
                    onChange={(e) => setSourceCode(e.target.value)}
                    rows={12}
                    className="w-full p-4 rounded-lg bg-zinc-950 border border-zinc-800 font-mono text-sm text-zinc-100 focus:outline-none focus:border-indigo-500"
                  />
                </div>
              </>
            ) : (
              <div className="p-8 rounded-xl bg-zinc-900/70 border border-zinc-800 text-center text-zinc-400">
                Select an assessment to begin.
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="rounded-xl bg-zinc-900/70 border border-zinc-800 overflow-hidden">
          {history.length === 0 ? (
            <div className="p-8 text-center text-zinc-400 text-sm">
              No submissions yet. Solve an assessment to see your history.
            </div>
          ) : (
            <div className="divide-y divide-zinc-800">
              {history.map((sub) => (
                <div key={sub.id} className="p-4 flex items-center justify-between">
                  <div className="flex items-center gap-3">
                    <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                    <div>
                      <p className="text-sm font-medium text-zinc-100">{sub.assessmentTitle}</p>
                      <p className="text-xs text-zinc-400">
                        {sub.language} • {sub.passedCases}/{sub.totalCases} test cases • {sub.executionTimeMs}ms
                      </p>
                    </div>
                  </div>
                  <div className="text-right">
                    <span className="text-sm font-bold text-indigo-400">{sub.score} pts</span>
                    <p className="text-xs text-zinc-500">{sub.status}</p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
