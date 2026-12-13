import React, { useState } from 'react';
import { Upload, Sparkles, CheckCircle2 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';

export const AIResumeAnalyzerPage: React.FC = () => {
  const [fileName, setFileName] = useState('Aarav_Mehta_Resume_2026.pdf');
  const [analyzed, setAnalyzed] = useState(true);
  const { toast } = useToast();

  const handleAnalyze = () => {
    setAnalyzed(true);
    toast({
      title: 'Resume Analyzed (Mock AI)',
      description: `Extracted skills and job match score for ${fileName}.`,
      type: 'success',
    });
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">AI Resume Analyzer</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Upload a candidate resume to extract skills, experience summary, and job match score.
        </p>
      </div>

      <Card>
        <CardContent className="p-6 flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#6366F1]/15 border border-[#6366F1]/30">
              <Upload className="h-5 w-5 text-[#6366F1]" />
            </div>
            <div>
              <p className="text-sm font-semibold text-[#F9FAFB]">{fileName}</p>
              <p className="text-xs text-[#9CA3AF]">PDF or DOCX • Mock AI Parser Ready</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setFileName('Elena_Rostova_CV_2026.pdf')}
            >
              Switch Sample
            </Button>
            <Button size="sm" onClick={handleAnalyze}>
              <Sparkles className="h-4 w-4" />
              Analyze Resume
            </Button>
          </div>
        </CardContent>
      </Card>

      {analyzed && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          <Card>
            <CardHeader>
              <span className="text-sm font-semibold text-[#F9FAFB]">Job Matching Score</span>
            </CardHeader>
            <CardContent className="flex flex-col items-center justify-center py-6">
              <div className="text-4xl font-bold text-[#22C55E]">94%</div>
              <p className="text-xs text-[#9CA3AF] mt-1">Strong match for Senior Frontend Engineer</p>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <span className="text-sm font-semibold text-[#F9FAFB]">Extracted Skills & Summary</span>
            </CardHeader>
            <CardContent className="space-y-4">
              <p className="text-xs text-[#9CA3AF] leading-relaxed">
                6+ years of experience building enterprise React & TypeScript applications, leading design system migrations, and optimizing Core Web Vitals.
              </p>
              <div className="flex flex-wrap gap-2">
                {['React (6y)', 'TypeScript (5y)', 'Next.js (4y)', 'Tailwind CSS', 'GraphQL', 'CI/CD'].map(
                  (skill) => (
                    <Badge key={skill} variant="primary">
                      <CheckCircle2 className="h-3 w-3" /> {skill}
                    </Badge>
                  )
                )}
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
