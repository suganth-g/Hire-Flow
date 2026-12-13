import React, { useState } from 'react';
import { Bot, Sparkles } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';

const sampleQuestions = [
  {
    q: 'How would you optimize a React dashboard rendering 10,000+ live candidate rows?',
    difficulty: 'Hard',
    followUp: 'How would you handle real-time WebSocket updates without causing layout thrashing?',
  },
  {
    q: 'Explain how TypeScript discriminated unions improve state management in complex forms.',
    difficulty: 'Medium',
    followUp: 'Can you compare this pattern with Zod runtime schema validation?',
  },
  {
    q: 'Walk through a time you resolved a critical production performance bottleneck.',
    difficulty: 'Behavioral',
    followUp: 'What metrics did you use to verify the improvement?',
  },
];

export const AIInterviewAssistantPage: React.FC = () => {
  const [role, setRole] = useState('Senior Frontend Engineer');
  const [difficulty, setDifficulty] = useState('Medium');
  const { toast } = useToast();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">AI Interview Assistant</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Generate tailored interview questions and follow-up prompts by role and difficulty.
        </p>
      </div>

      <Card>
        <CardContent className="p-4 flex flex-col sm:flex-row gap-3 items-end">
          <div className="flex-1 w-full">
            <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Target Role</label>
            <input
              value={role}
              onChange={(e) => setRole(e.target.value)}
              className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            />
          </div>
          <div className="w-full sm:w-44">
            <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Difficulty</label>
            <select
              value={difficulty}
              onChange={(e) => setDifficulty(e.target.value)}
              className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            >
              <option value="Easy">Easy</option>
              <option value="Medium">Medium</option>
              <option value="Hard">Hard</option>
            </select>
          </div>
          <Button
            onClick={() =>
              toast({
                title: 'Questions Generated (Mock AI)',
                description: `Generated ${difficulty} questions for ${role}.`,
                type: 'success',
              })
            }
          >
            <Sparkles className="h-4 w-4" />
            Generate
          </Button>
        </CardContent>
      </Card>

      <div className="space-y-3">
        {sampleQuestions.map((item, idx) => (
          <Card key={idx}>
            <CardHeader className="py-3">
              <div className="flex items-center gap-2">
                <Bot className="h-4 w-4 text-[#6366F1]" />
                <span className="text-xs font-semibold text-[#F9FAFB]">Question {idx + 1}</span>
              </div>
              <Badge variant="primary">{item.difficulty}</Badge>
            </CardHeader>
            <CardContent className="space-y-2">
              <p className="text-sm font-medium text-[#F9FAFB]">{item.q}</p>
              <p className="text-xs text-[#9CA3AF]">
                <span className="text-[#8B5CF6] font-medium">Suggested Follow-up:</span> {item.followUp}
              </p>
            </CardContent>
          </Card>
        ))}
      </div>
    </div>
  );
};
