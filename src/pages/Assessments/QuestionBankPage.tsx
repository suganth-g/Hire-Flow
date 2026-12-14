import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Code2, Search } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { codingApi } from '@/services/hireflowApi';

const difficultyVariant: Record<string, 'success' | 'warning' | 'error'> = {
  EASY: 'success',
  MEDIUM: 'warning',
  HARD: 'error',
};

export const QuestionBankPage: React.FC = () => {
  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('ALL');
  const navigate = useNavigate();

  const { data: problems = [], isLoading } = useQuery({
    queryKey: ['question-bank', difficulty, search],
    queryFn: () => codingApi.listProblems({ difficulty, search }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Question Bank</h1>
        <p className="text-sm text-slate-500 mt-1">
          PostgreSQL-backed algorithmic and system design problems for technical assessments.
        </p>
      </div>

      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1 max-w-md">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search problems..."
            className="w-full rounded-lg border border-slate-300 bg-white pl-9 pr-3 py-2 text-sm text-slate-900"
          />
        </div>
        <select
          value={difficulty}
          onChange={(e) => setDifficulty(e.target.value)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
        >
          <option value="ALL">All Difficulties</option>
          <option value="EASY">Easy</option>
          <option value="MEDIUM">Medium</option>
          <option value="HARD">Hard</option>
        </select>
      </div>

      {isLoading ? (
        <div className="h-32 rounded-xl bg-slate-100 animate-pulse" />
      ) : problems.length === 0 ? (
        <div className="p-8 rounded-xl bg-white border border-slate-200 text-center text-sm text-slate-500">
          No problems matched your search criteria.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {problems.map((p) => (
            <Card key={p.id} className="hover:border-blue-400 transition-colors">
              <CardContent className="p-5 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <Badge variant={difficultyVariant[p.difficulty] || 'warning'}>{p.difficulty}</Badge>
                  <span className="text-xs text-slate-500">{p.timeLimitMs}ms limit</span>
                </div>
                <h3 className="text-base font-semibold text-slate-900">{p.title}</h3>
                <div className="flex flex-wrap gap-1.5">
                  {p.topics.map((t) => (
                    <span key={t} className="text-[11px] px-2 py-0.5 rounded-full bg-slate-100 text-slate-600">
                      {t}
                    </span>
                  ))}
                </div>
                <div className="pt-2 flex items-center justify-end border-t border-slate-200">
                  <Button size="sm" variant="secondary" onClick={() => navigate('/assessments')}>
                    <Code2 className="h-3.5 w-3.5" />
                    Solve in Workspace
                  </Button>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
};
