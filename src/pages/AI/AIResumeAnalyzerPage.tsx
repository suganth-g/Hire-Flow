import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Upload, CheckCircle2, FileText, Sparkles, AlertTriangle, Edit3 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { aiApi, phase12AiApi, usersApi, type ResumeParseDto } from '@/services/hireflowApi';

export const AIResumeAnalyzerPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [rawText, setRawText] = useState('');
  const [selectedResume, setSelectedResume] = useState<ResumeParseDto | null>(null);
  const [editSkills, setEditSkills] = useState('');
  const [editLocation, setEditLocation] = useState('');
  const [editYears, setEditYears] = useState(0);

  const { data: profile } = useQuery({
    queryKey: ['user-profile'],
    queryFn: usersApi.getMe,
  });

  const { data: aiStatus } = useQuery({
    queryKey: ['ai-status'],
    queryFn: aiApi.getStatus,
  });

  const { data: parsedResumes = [] } = useQuery({
    queryKey: ['phase12-resumes'],
    queryFn: () => phase12AiApi.listResumes(),
    retry: false,
  });

  const selectForEdit = (r: ResumeParseDto) => {
    setSelectedResume(r);
    setEditSkills(r.technicalSkills || '');
    setEditLocation(r.location || '');
    setEditYears(r.experienceYears || 0);
  };

  const parseTextMutation = useMutation({
    mutationFn: () => phase12AiApi.parseResumeText({ fileName: 'pasted-resume.txt', rawText }),
    onSuccess: (res) => {
      toast({ title: 'Resume extracted successfully', type: 'success' });
      selectForEdit(res);
      setRawText('');
      queryClient.invalidateQueries({ queryKey: ['phase12-resumes'] });
    },
    onError: (err: unknown) => {
      const msg = err instanceof Error ? err.message : 'Unable to parse resume text';
      toast({ title: msg, type: 'error' });
    },
  });

  const correctMutation = useMutation({
    mutationFn: () => {
      if (!selectedResume) throw new Error('No resume selected');
      return phase12AiApi.correctResume(selectedResume.jobId, {
        technicalSkills: editSkills,
        location: editLocation,
        experienceYears: editYears,
      });
    },
    onSuccess: (updated) => {
      toast({ title: 'Recruiter correction saved', type: 'success' });
      selectForEdit(updated);
      queryClient.invalidateQueries({ queryKey: ['phase12-resumes'] });
    },
    onError: () => toast({ title: 'Correction requires recruiter permissions', type: 'error' }),
  });

  const skills = (profile?.technicalSkills || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  const handleResumeUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const parsed = await phase12AiApi.uploadResume(file);
      toast({ title: 'PDF/DOCX parsed securely', type: 'success' });
      selectForEdit(parsed);
      queryClient.invalidateQueries({ queryKey: ['phase12-resumes'] });
    } catch {
      try {
        await usersApi.uploadResume(file);
        toast({ title: 'Resume uploaded to profile', type: 'success' });
      } catch {
        toast({ title: 'Invalid or unsupported resume (.pdf or .docx required)', type: 'error' });
      }
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">AI Resume Intelligence &amp; Parser</h1>
          <p className="text-sm text-slate-500 mt-1">
            Extract structured skills, experience, confidence, and missing fields from PDF/DOCX resumes with recruiter verification.
          </p>
        </div>
        <Badge variant={aiStatus?.configured ? 'success' : 'warning'}>
          {aiStatus?.configured ? 'LLM Provider Connected' : 'Deterministic AI Mode'}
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
                {profile?.resumeUrl ? `Profile Resume: ${profile.resumeUrl}` : 'Upload PDF or DOCX Resume'}
              </p>
              <p className="text-xs text-slate-500">
                Strict magic-byte validation, SHA-256 duplicate detection, and private storage (max 5 MB).
              </p>
            </div>
          </div>
          <label className="cursor-pointer">
            <input type="file" accept=".pdf,.docx" className="hidden" onChange={handleResumeUpload} />
            <span className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold">
              <Upload className="h-3.5 w-3.5" /> Upload &amp; Parse Resume
            </span>
          </label>
        </CardContent>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-slate-900 flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-blue-600" /> Quick Text Extraction
            </span>
          </CardHeader>
          <CardContent className="space-y-3">
            <textarea
              rows={5}
              value={rawText}
              onChange={(e) => setRawText(e.target.value)}
              placeholder="Paste candidate resume summary (name, email, years of experience, Java, Spring Boot, React, PostgreSQL, Education...)"
              className="w-full rounded-xl border border-slate-300 bg-white p-3 text-sm text-slate-900 focus:border-blue-500 focus:outline-none"
            />
            <Button
              onClick={() => parseTextMutation.mutate()}
              disabled={parseTextMutation.isPending || rawText.trim().length < 20}
            >
              {parseTextMutation.isPending ? 'Extracting...' : 'Parse Structured Resume'}
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <span className="text-sm font-semibold text-slate-900">Your Profile Technical Skills</span>
            <Button size="sm" variant="secondary" onClick={() => window.location.assign('/settings')}>
              Edit in Settings
            </Button>
          </CardHeader>
          <CardContent className="space-y-3">
            {skills.length === 0 ? (
              <p className="text-xs text-slate-500">
                No technical skills configured on your personal profile yet.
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

      <Card>
        <CardHeader>
          <span className="text-sm font-semibold text-slate-900">
            Parsed Resume Version History ({parsedResumes.length})
          </span>
        </CardHeader>
        <CardContent className="space-y-4">
          {parsedResumes.length === 0 ? (
            <p className="text-xs text-slate-500">No resumes parsed yet in your organization.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {parsedResumes.map((r) => (
                <div
                  key={r.jobId}
                  onClick={() => selectForEdit(r)}
                  className={`cursor-pointer rounded-xl border p-4 transition ${
                    selectedResume?.jobId === r.jobId
                      ? 'border-blue-500 bg-blue-50/40'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-slate-900">
                      {r.fullName || r.fileName} <span className="text-xs text-slate-400">v{r.version}</span>
                    </p>
                    <div className="flex items-center gap-1.5">
                      {r.duplicateOfJobId && <Badge variant="warning">Duplicate of #{r.duplicateOfJobId}</Badge>}
                      {r.recruiterCorrected && <Badge variant="success">Verified</Badge>}
                      <Badge variant="primary">{Math.round((r.confidenceScore || 0) * 100)}% conf</Badge>
                    </div>
                  </div>
                  <p className="text-xs text-slate-500 mt-1">
                    {r.email || 'Email not detected'} • {r.location || 'Location unspecified'} • {r.experienceYears ?? 0} yrs
                  </p>
                  <p className="text-xs text-slate-700 mt-2">
                    <span className="font-medium">Skills:</span> {r.technicalSkills || 'None detected'}
                  </p>
                  {r.missingFields && (
                    <p className="text-xs text-amber-700 mt-1 flex items-center gap-1">
                      <AlertTriangle className="h-3 w-3" /> Missing: {r.missingFields}
                    </p>
                  )}
                </div>
              ))}
            </div>
          )}

          {selectedResume && (
            <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-3">
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold text-slate-900 flex items-center gap-1.5">
                  <Edit3 className="h-4 w-4 text-blue-600" /> Recruiter Manual Correction — Job #{selectedResume.jobId}
                </p>
                <span className="text-xs text-slate-500">Source file: {selectedResume.fileName}</span>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <input
                  value={editSkills}
                  onChange={(e) => setEditSkills(e.target.value)}
                  placeholder="Technical Skills (comma-separated)"
                  className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
                />
                <input
                  value={editLocation}
                  onChange={(e) => setEditLocation(e.target.value)}
                  placeholder="Location"
                  className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
                />
                <input
                  type="number"
                  min={0}
                  max={50}
                  value={editYears}
                  onChange={(e) => setEditYears(Number(e.target.value))}
                  placeholder="Years Experience"
                  className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
                />
              </div>
              <Button size="sm" onClick={() => correctMutation.mutate()} disabled={correctMutation.isPending}>
                {correctMutation.isPending ? 'Saving...' : 'Save Recruiter Verification'}
              </Button>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
};
