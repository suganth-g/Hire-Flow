import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { enterpriseApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Briefcase, Plus, MapPin, Building2 } from 'lucide-react';

interface JobRecord {
  id: number;
  title: string;
  description: string;
  department?: string;
  location?: string;
  employmentType: string;
  status: string;
  vacancies: number;
}

export const JobsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [showCreate, setShowCreate] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [department, setDepartment] = useState('Engineering');
  const [location, setLocation] = useState('Remote');

  const { data: jobs = [], isLoading } = useQuery<JobRecord[]>({
    queryKey: ['enterprise-jobs'],
    queryFn: () => enterpriseApi.listJobs(1),
  });

  const createMutation = useMutation({
    mutationFn: () => enterpriseApi.createJob({ title, description, department, location }),
    onSuccess: () => {
      toast({ title: 'Job posting created', type: 'success' });
      setShowCreate(false);
      setTitle('');
      setDescription('');
      queryClient.invalidateQueries({ queryKey: ['enterprise-jobs'] });
    },
    onError: () => toast({ title: 'Failed to create job posting', type: 'error' }),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Job &amp; Vacancy Management</h1>
          <p className="text-sm text-slate-500 mt-1">
            Create and manage organization job postings persisted in PostgreSQL
          </p>
        </div>
        <button
          onClick={() => setShowCreate((v) => !v)}
          className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium flex items-center gap-2 self-start"
        >
          <Plus className="w-4 h-4" /> Create Job
        </button>
      </div>

      {showCreate && (
        <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">New Job Posting</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <input
              type="text"
              placeholder="Job Title (e.g. Senior Java Engineer)"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="text"
              placeholder="Department"
              value={department}
              onChange={(e) => setDepartment(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="text"
              placeholder="Location"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="text"
              placeholder="Description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button onClick={() => setShowCreate(false)} className="px-4 py-2 rounded-lg bg-slate-100 text-slate-700 text-sm">
              Cancel
            </button>
            <button
              onClick={() => createMutation.mutate()}
              disabled={!title || createMutation.isPending}
              className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium"
            >
              {createMutation.isPending ? 'Saving...' : 'Publish Job'}
            </button>
          </div>
        </div>
      )}

      {isLoading ? (
        <div className="h-32 rounded-xl bg-slate-100 animate-pulse" />
      ) : jobs.length === 0 ? (
        <div className="p-8 rounded-xl bg-white border border-slate-200 text-center text-slate-500 text-sm">
          No job postings yet. Click &quot;Create Job&quot; above to publish your first role.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {jobs.map((job) => (
            <div key={job.id} className="p-5 rounded-xl bg-white border border-slate-200 shadow-sm space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Briefcase className="w-4 h-4 text-blue-600" />
                  <h3 className="font-semibold text-slate-900">{job.title}</h3>
                </div>
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 font-medium">
                  {job.status}
                </span>
              </div>
              <p className="text-xs text-slate-600 line-clamp-2">{job.description}</p>
              <div className="flex items-center gap-4 text-xs text-slate-500">
                <span className="flex items-center gap-1">
                  <Building2 className="w-3.5 h-3.5" /> {job.department || 'General'}
                </span>
                <span className="flex items-center gap-1">
                  <MapPin className="w-3.5 h-3.5" /> {job.location || 'Remote'}
                </span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
