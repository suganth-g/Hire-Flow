import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Upload, CheckCircle2, FileText } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { aiApi, usersApi } from '@/services/hireflowApi';

export const AIResumeAnalyzerPage: React.FC = () => {
  const { toast } = useToast();

  const { data: profile } = useQuery({
    queryKey: ['user-profile'],
    queryFn: usersApi.getMe,
  });

  const { data: aiStatus } = useQuery({
    queryKey: ['ai-status'],
    queryFn: aiApi.getStatus,
  });

  const skills = (profile?.technicalSkills || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  const handleResumeUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      await usersApi.uploadResume(file);
      toast({ title: 'Resume uploaded securely', type: 'success' });
    } catch {
      toast({ title: 'Unsupported file type (.pdf, .doc, .docx only)', type: 'error' });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">AI Resume &amp; Profile Analyzer</h1>
          <p className="text-sm text-slate-500 mt-1">
            Upload your resume and review parsed technical skills stored on your HireFlow profile.
          </p>
        </div>
        <Badge variant={aiStatus?.configured ? 'success' : 'warning'}>
          {aiStatus?.configured ? 'LLM Provider Connected' : 'Fallback Mode (Set AI_API_KEY)'}
        </Badge>
      </div>

      <Card>
        <CardContent className="p-6 flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-blue-50 border border-blue-200">
              <FileText className="h-5 w-5 text-blue-600" />
            </div>
            <div>
              <p className="text-sm font-semibold text-slate-900">
                {profile?.resumeUrl ? `Uploaded: ${profile.resumeUrl}` : 'No resume uploaded yet'}
              </p>
              <p className="text-xs text-slate-500">Accepted formats: PDF, DOC, DOCX (max 10MB)</p>
            </div>
          </div>
          <label className="cursor-pointer">
            <input type="file" accept=".pdf,.doc,.docx" className="hidden" onChange={handleResumeUpload} />
            <span className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold">
              <Upload className="h-3.5 w-3.5" /> Upload Resume
            </span>
          </label>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <span className="text-sm font-semibold text-slate-900">Profile Technical Skills</span>
          <Button size="sm" variant="secondary" onClick={() => window.location.assign('/settings')}>
            Edit Skills in Settings
          </Button>
        </CardHeader>
        <CardContent className="space-y-3">
          {skills.length === 0 ? (
            <p className="text-xs text-slate-500">
              No technical skills configured on your profile yet. Add comma-separated skills in Settings.
            </p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {skills.map((skill) => (
                <Badge key={skill} variant="primary">
                  <CheckCircle2 className="h-3 w-3" /> {skill}
                </Badge>
              ))}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
};
