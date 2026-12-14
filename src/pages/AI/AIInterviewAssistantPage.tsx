import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { aiApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Sparkles, BookOpen, ShieldAlert } from 'lucide-react';

export const AIInterviewAssistantPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [jobRole, setJobRole] = useState('Backend Engineer');
  const [topic, setTopic] = useState('Data Structures');
  const [difficulty, setDifficulty] = useState('MEDIUM');
  const [language, setLanguage] = useState('Java');

  const { data: status } = useQuery({
    queryKey: ['ai-status'],
    queryFn: aiApi.getStatus,
  });

  const { data: questions = [], isLoading } = useQuery({
    queryKey: ['ai-questions'],
    queryFn: aiApi.listQuestions,
  });

  const generateMutation = useMutation({
    mutationFn: () => aiApi.generateQuestion({ jobRole, topic, difficulty, language }),
    onSuccess: () => {
      toast({ title: 'AI question generated & saved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['ai-questions'] });
    },
    onError: () => toast({ title: 'Failed to generate question', type: 'error' }),
  });

  return (
    <div className="space-y-6 max-w-5xl">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">AI Interview Intelligence &amp; Question Generator</h1>
          <p className="text-sm text-slate-500 mt-1">
            Generate structured technical interview questions with evaluation rubrics
          </p>
        </div>
        <span className={`px-3 py-1 rounded-full text-xs font-medium border ${
          status?.configured
            ? 'bg-green-50 border-green-200 text-green-700'
            : 'bg-amber-50 border-amber-200 text-amber-700'
        }`}>
          {status?.configured ? 'LLM Provider Connected' : 'Fallback Mode (Set AI_API_KEY)'}
        </span>
      </div>

      <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
        <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
          <Sparkles className="w-4 h-4 text-blue-600" /> Generate Interview Question
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          <input
            type="text"
            value={jobRole}
            onChange={(e) => setJobRole(e.target.value)}
            placeholder="Job Role"
            className="px-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
          />
          <input
            type="text"
            value={topic}
            onChange={(e) => setTopic(e.target.value)}
            placeholder="Topic"
            className="px-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
          />
          <select
            value={difficulty}
            onChange={(e) => setDifficulty(e.target.value)}
            className="px-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
          >
            <option value="EASY">Easy</option>
            <option value="MEDIUM">Medium</option>
            <option value="HARD">Hard</option>
          </select>
          <select
            value={language}
            onChange={(e) => setLanguage(e.target.value)}
            className="px-3 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
          >
            {['Java', 'Python', 'C', 'C++', 'JavaScript', 'TypeScript'].map((l) => (
              <option key={l} value={l}>{l}</option>
            ))}
          </select>
        </div>
        <button
          onClick={() => generateMutation.mutate()}
          disabled={generateMutation.isPending}
          className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium flex items-center gap-2"
        >
          <Sparkles className="w-4 h-4" />
          {generateMutation.isPending ? 'Generating...' : 'Generate Question'}
        </button>
      </div>

      <div className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold text-slate-900 flex items-center gap-2">
            <BookOpen className="w-4 h-4 text-blue-600" /> Generated Question Bank ({questions.length})
          </h2>
          <span className="text-xs text-slate-500 flex items-center gap-1">
            <ShieldAlert className="w-3.5 h-3.5" /> AI-generated reference material — review before use
          </span>
        </div>

        {isLoading ? (
          <div className="h-28 rounded-xl bg-slate-100 animate-pulse" />
        ) : questions.length === 0 ? (
          <div className="p-8 rounded-xl bg-white border border-slate-200 text-center text-slate-500 text-sm">
            No AI questions generated yet. Use the form above to generate one.
          </div>
        ) : (
          questions.map((q) => (
            <div key={q.id} className="p-5 rounded-xl bg-white border border-slate-200 shadow-sm space-y-2">
              <div className="flex items-center justify-between gap-2">
                <h3 className="font-semibold text-slate-900">{q.title}</h3>
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 font-medium">
                  {q.difficulty}
                </span>
              </div>
              <p className="text-sm text-slate-700">{q.description}</p>
              <div className="text-xs text-slate-500 pt-2 border-t border-slate-100">
                <strong>Rubric:</strong> {q.evaluationRubric}
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
};
