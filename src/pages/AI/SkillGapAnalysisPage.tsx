import React from 'react';
import { Target, CheckCircle2, AlertTriangle } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';

export const SkillGapAnalysisPage: React.FC = () => {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Skill Gap Analysis</h1>
        <p className="text-sm text-[#9CA3AF] mt-1">
          Compare candidate capabilities against role requirements and identify growth areas.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-[#F9FAFB]">Current Skills</span>
            <CheckCircle2 className="h-4 w-4 text-[#22C55E]" />
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {['React', 'TypeScript', 'Next.js', 'Tailwind CSS', 'REST APIs'].map((s) => (
              <Badge key={s} variant="success">
                {s}
              </Badge>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-[#F9FAFB]">Required Skills</span>
            <Target className="h-4 w-4 text-[#6366F1]" />
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {['React', 'TypeScript', 'GraphQL', 'WebSockets', 'Micro-frontends'].map((s) => (
              <Badge key={s} variant="primary">
                {s}
              </Badge>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-[#F9FAFB]">Missing Skills</span>
            <AlertTriangle className="h-4 w-4 text-[#F59E0B]" />
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {['GraphQL', 'Micro-frontends'].map((s) => (
              <Badge key={s} variant="warning">
                {s}
              </Badge>
            ))}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <span className="text-sm font-semibold text-[#F9FAFB]">Improvement Recommendations</span>
        </CardHeader>
        <CardContent className="space-y-2 text-xs text-[#9CA3AF]">
          <p>• Assign a 45-minute GraphQL schema & caching assessment before Final Round.</p>
          <p>• Pair with Staff Frontend Architect during onboarding for micro-frontend federation.</p>
        </CardContent>
      </Card>
    </div>
  );
};
