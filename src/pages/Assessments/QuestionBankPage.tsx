import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Code2, Search } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { mockCodingProblems } from '@/data/mockAssessments';
import type { Difficulty } from '@/types';

const difficultyVariant: Record<Difficulty, 'success' | 'warning' | 'error'> = {
  Easy: 'success',
  Medium: 'warning',
  Hard: 'error',
};

export const QuestionBankPage: React.FC = () => {
  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('All');
  const navigate = useNavigate();

  const filtered = mockCodingProblems.filter((p) => {
    const matchesSearch =
      p.title.toLowerCase().includes(search.toLowerCase()) ||
      p.category.toLowerCase().includes(search.toLowerCase());
    const matchesDiff = difficulty === 'All' || p.difficulty === difficulty;
    return matchesSearch && matchesDiff;
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Question Bank</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Curated algorithmic and system design problems for technical assessments.
        </p>
      </div>

      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1 max-w-md">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#9CA3AF]" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search problems or categories..."
            className="w-full rounded-lg border border-[#30363D] bg-[#161B22] pl-9 pr-3 py-2 text-sm text-[#F9FAFB] placeholder-[#9CA3AF] focus:border-[#6366F1] focus:outline-none"
          />
        </div>
        <select
          value={difficulty}
          onChange={(e) => setDifficulty(e.target.value)}
          className="rounded-lg border border-[#30363D] bg-[#161B22] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
        >
          <option value="All">All Difficulties</option>
          <option value="Easy">Easy</option>
          <option value="Medium">Medium</option>
          <option value="Hard">Hard</option>
        </select>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {filtered.map((p) => (
          <Card key={p.id} className="hover:border-[#6366F1]/40 transition-colors">
            <CardContent className="p-5 space-y-3">
              <div className="flex items-start justify-between gap-2">
                <Badge variant={difficultyVariant[p.difficulty]}>{p.difficulty}</Badge>
                <span className="text-xs text-[#9CA3AF]">{p.acceptanceRate}% acceptance</span>
              </div>
              <h3 className="text-base font-semibold text-[#F9FAFB]">{p.title}</h3>
              <p className="text-xs text-[#9CA3AF]">{p.category}</p>
              <div className="pt-2 flex items-center justify-between border-t border-[#30363D]">
                <span className="text-xs text-[#9CA3AF]">{p.totalSubmissions} submissions</span>
                <Button size="sm" variant="secondary" onClick={() => navigate('/assessments')}>
                  <Code2 className="h-3.5 w-3.5" />
                  Open
                </Button>
              </div>
            </CardContent>
          </Card>
        ))}
      </div>
    </div>
  );
};
