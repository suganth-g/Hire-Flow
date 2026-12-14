import React, { useState, useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import Editor from '@monaco-editor/react';
import { codingApi, type CodeExecutionOutcome } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Search, Play, Send, History, Code2, CheckCircle2, Terminal } from 'lucide-react';

export const CodingAssessmentsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('ALL');
  const [selectedProblemId, setSelectedProblemId] = useState<number | null>(null);
  const [selectedLangId, setSelectedLangId] = useState<number | null>(null);
  const [sourceCode, setSourceCode] = useState('');
  const [customInput, setCustomInput] = useState('');
  const [runOutput, setRunOutput] = useState<CodeExecutionOutcome | null>(null);
  const [activeTab, setActiveTab] = useState<'solve' | 'history'>('solve');

  const { data: languages = [] } = useQuery({
    queryKey: ['coding-languages'],
    queryFn: codingApi.getLanguages,
  });

  const { data: problems = [], isLoading } = useQuery({
    queryKey: ['coding-problems', difficulty, search],
    queryFn: () => codingApi.listProblems({ difficulty, search }),
  });

  const activeProblemId = selectedProblemId ?? problems[0]?.id ?? null;
  const activeLang = languages.find((l) => l.id === selectedLangId) ?? languages[0] ?? null;

  useEffect(() => {
    if (activeLang && !sourceCode) {
      setSourceCode(activeLang.defaultTemplate);
    }
  }, [activeLang, sourceCode]);

  const { data: detail } = useQuery({
    queryKey: ['coding-problem-detail', activeProblemId],
    queryFn: () => codingApi.getProblem(activeProblemId!),
    enabled: !!activeProblemId,
  });

  const { data: submissions = [] } = useQuery({
    queryKey: ['coding-submissions'],
    queryFn: codingApi.getSubmissions,
  });

  const runMutation = useMutation({
    mutationFn: () => {
      if (!activeProblemId || !activeLang) throw new Error('Select a problem and language');
      return codingApi.runCode(activeProblemId, {
        languageId: activeLang.id,
        sourceCode,
        customInput,
      });
    },
    onSuccess: (res) => {
      setRunOutput(res);
      toast({ title: `Run: ${res.status}`, type: res.status === 'ACCEPTED' ? 'success' : 'info' });
    },
    onError: () => toast({ title: 'Execution failed', type: 'error' }),
  });

  const submitMutation = useMutation({
    mutationFn: () => {
      if (!activeProblemId || !activeLang) throw new Error('Select a problem and language');
      return codingApi.submitCode(activeProblemId, {
        languageId: activeLang.id,
        sourceCode,
      });
    },
    onSuccess: (res) => {
      toast({
        title: `${res.verdict} (${res.passedCases}/${res.totalCases} passed)`,
        type: res.verdict === 'ACCEPTED' ? 'success' : 'error',
      });
      queryClient.invalidateQueries({ queryKey: ['coding-submissions'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      setActiveTab('history');
    },
    onError: () => toast({ title: 'Submission failed', type: 'error' }),
  });

  const handleLanguageChange = (langId: number) => {
    setSelectedLangId(langId);
    const found = languages.find((l) => l.id === langId);
    if (found) {
      setSourceCode(found.defaultTemplate);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Coding Engine &amp; DSA Workspace</h1>
          <p className="text-sm text-slate-500 mt-1">
            Solve algorithmic problems with Monaco Editor and isolated sandbox execution
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={() => setActiveTab('solve')}
            className={`px-3.5 py-2 rounded-lg text-sm font-medium flex items-center gap-2 transition-colors ${
              activeTab === 'solve'
                ? 'bg-blue-600 text-white'
                : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50'
            }`}
          >
            <Code2 className="w-4 h-4" /> Workspace
          </button>
          <button
            onClick={() => setActiveTab('history')}
            className={`px-3.5 py-2 rounded-lg text-sm font-medium flex items-center gap-2 transition-colors ${
              activeTab === 'history'
                ? 'bg-blue-600 text-white'
                : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50'
            }`}
          >
            <History className="w-4 h-4" /> Submissions ({submissions.length})
          </button>
        </div>
      </div>

      {activeTab === 'solve' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left: Problem List */}
          <div className="lg:col-span-4 space-y-4">
            <div className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm space-y-3">
              <div className="relative">
                <Search className="w-4 h-4 text-slate-400 absolute left-3 top-3" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search DSA problems..."
                  className="w-full pl-9 pr-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
                />
              </div>
              <select
                value={difficulty}
                onChange={(e) => setDifficulty(e.target.value)}
                className="w-full px-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
              >
                <option value="ALL">All Difficulties</option>
                <option value="EASY">Easy</option>
                <option value="MEDIUM">Medium</option>
                <option value="HARD">Hard</option>
              </select>
            </div>

            <div className="space-y-2.5">
              {isLoading ? (
                <div className="h-32 rounded-xl bg-slate-100 animate-pulse" />
              ) : (
                problems.map((p) => (
                  <button
                    key={p.id}
                    onClick={() => {
                      setSelectedProblemId(p.id);
                      setRunOutput(null);
                    }}
                    className={`w-full text-left p-4 rounded-xl border transition-colors ${
                      activeProblemId === p.id
                        ? 'bg-blue-50 border-blue-500'
                        : 'bg-white border-slate-200 hover:border-slate-300'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <h3 className="font-semibold text-slate-900 text-sm">{p.title}</h3>
                      <span className="text-xs px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-medium">
                        {p.difficulty}
                      </span>
                    </div>
                    <div className="flex flex-wrap gap-1.5 mt-2">
                      {p.topics.map((t) => (
                        <span key={t} className="text-[11px] px-2 py-0.5 rounded-full bg-slate-100 text-slate-600">
                          {t}
                        </span>
                      ))}
                    </div>
                  </button>
                ))
              )}
            </div>
          </div>

          {/* Right: Problem Description + Monaco Editor + Console */}
          <div className="lg:col-span-8 space-y-4">
            {detail ? (
              <>
                <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-3">
                  <div className="flex items-center justify-between">
                    <h2 className="text-lg font-bold text-slate-900">{detail.title}</h2>
                    <span className="text-xs px-2.5 py-1 rounded-full bg-blue-50 text-blue-700 font-medium">
                      {detail.difficulty}
                    </span>
                  </div>
                  <p className="text-sm text-slate-700 leading-relaxed">{detail.description}</p>
                  {detail.examples && (
                    <pre className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs text-slate-800 whitespace-pre-wrap">
                      {detail.examples}
                    </pre>
                  )}
                  {detail.constraints && (
                    <p className="text-xs text-slate-500">
                      <strong>Constraints:</strong> {detail.constraints}
                    </p>
                  )}
                </div>

                <div className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <select
                      value={activeLang?.id ?? ''}
                      onChange={(e) => handleLanguageChange(Number(e.target.value))}
                      className="px-3 py-1.5 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
                    >
                      {languages.map((lang) => (
                        <option key={lang.id} value={lang.id}>
                          {lang.name} ({lang.version})
                        </option>
                      ))}
                    </select>
                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => runMutation.mutate()}
                        disabled={runMutation.isPending}
                        className="px-3.5 py-2 rounded-lg bg-slate-100 hover:bg-slate-200 text-sm font-medium text-slate-800 flex items-center gap-1.5"
                      >
                        <Play className="w-4 h-4" />
                        {runMutation.isPending ? 'Running...' : 'Run Code'}
                      </button>
                      <button
                        onClick={() => submitMutation.mutate()}
                        disabled={submitMutation.isPending}
                        className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-sm font-medium text-white flex items-center gap-1.5"
                      >
                        <Send className="w-4 h-4" />
                        {submitMutation.isPending ? 'Submitting...' : 'Submit'}
                      </button>
                    </div>
                  </div>

                  <div className="border border-slate-200 rounded-lg overflow-hidden">
                    <Editor
                      height="360px"
                      language={activeLang?.monacoId || 'java'}
                      value={sourceCode}
                      onChange={(val) => setSourceCode(val ?? '')}
                      theme="vs"
                      options={{
                        minimap: { enabled: false },
                        fontSize: 14,
                        automaticLayout: true,
                        scrollBeyondLastLine: false,
                      }}
                    />
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                    <div>
                      <label className="text-xs font-medium text-slate-600 block mb-1">Custom Input (stdin)</label>
                      <textarea
                        rows={3}
                        value={customInput}
                        onChange={(e) => setCustomInput(e.target.value)}
                        placeholder="Optional custom input..."
                        className="w-full p-2.5 rounded-lg bg-slate-50 border border-slate-300 font-mono text-xs text-slate-900"
                      />
                    </div>
                    <div>
                      <label className="text-xs font-medium text-slate-600 flex items-center gap-1 mb-1">
                        <Terminal className="w-3.5 h-3.5" /> Console Output
                      </label>
                      <div className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 font-mono text-xs text-slate-800 min-h-[74px]">
                        {runOutput ? (
                          <div>
                            <div className="font-semibold text-blue-700">{runOutput.status} ({runOutput.executionTimeMs}ms)</div>
                            {runOutput.stdout && <pre className="mt-1 whitespace-pre-wrap">{runOutput.stdout}</pre>}
                            {runOutput.stderr && <pre className="mt-1 text-red-600 whitespace-pre-wrap">{runOutput.stderr}</pre>}
                            {runOutput.compileOutput && <pre className="mt-1 text-red-600 whitespace-pre-wrap">{runOutput.compileOutput}</pre>}
                          </div>
                        ) : (
                          <span className="text-slate-400">Run your code to see output here.</span>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              </>
            ) : (
              <div className="p-8 rounded-xl bg-white border border-slate-200 text-center text-slate-500">
                Select a problem to begin coding.
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="rounded-xl bg-white border border-slate-200 shadow-sm overflow-hidden">
          {submissions.length === 0 ? (
            <div className="p-8 text-center text-slate-500 text-sm">
              No submissions yet. Solve a problem to see your history.
            </div>
          ) : (
            <div className="divide-y divide-slate-200">
              {submissions.map((sub) => (
                <div key={sub.id} className="p-4 flex items-center justify-between">
                  <div className="flex items-center gap-3">
                    <CheckCircle2 className={`w-5 h-5 ${sub.verdict === 'ACCEPTED' ? 'text-green-600' : 'text-amber-500'}`} />
                    <div>
                      <p className="text-sm font-medium text-slate-900">{sub.problemTitle}</p>
                      <p className="text-xs text-slate-500">
                        {sub.languageName} • {sub.passedCases}/{sub.totalCases} test cases • {sub.executionTimeMs}ms
                      </p>
                    </div>
                  </div>
                  <div className="text-right">
                    <span className="text-sm font-bold text-blue-600">{sub.verdict}</span>
                    <p className="text-xs text-slate-500">{sub.score} pts</p>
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
