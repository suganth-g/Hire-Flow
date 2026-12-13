import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
  Plus,
  MapPin,
  Clock,
  Users,
  DollarSign,
  LayoutGrid,
  List,
  Search,
} from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { mockJobs } from '@/data/mockJobs';
import type { Job, JobStatus } from '@/types';

const createJobSchema = z.object({
  title: z.string().min(3, 'Job title must be at least 3 characters'),
  department: z.string().min(2, 'Department is required'),
  location: z.string().min(2, 'Location is required'),
  employmentType: z.enum(['Full-time', 'Part-time', 'Contract', 'Internship']),
  experienceRequired: z.string().min(1, 'Experience is required'),
  salaryRange: z.string().min(3, 'Salary range is required'),
  requiredSkills: z.string().min(2, 'Enter at least one skill'),
  deadline: z.string().min(4, 'Deadline is required'),
  description: z.string().min(10, 'Description must be at least 10 characters'),
});

type CreateJobForm = z.infer<typeof createJobSchema>;

const statusVariant: Record<JobStatus, 'success' | 'warning' | 'error' | 'default'> = {
  Active: 'success',
  Paused: 'warning',
  Closed: 'error',
  Draft: 'default',
};

export const JobsPage: React.FC = () => {
  const [jobs, setJobs] = useState<Job[]>(mockJobs);
  const [viewMode, setViewMode] = useState<'grid' | 'table'>('grid');
  const [search, setSearch] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const { toast } = useToast();

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateJobForm>({
    resolver: zodResolver(createJobSchema),
    defaultValues: {
      employmentType: 'Full-time',
      deadline: '2027-01-15',
    },
  });

  const onSubmit = (data: CreateJobForm) => {
    const newJob: Job = {
      id: `job-${Date.now()}`,
      title: data.title,
      department: data.department,
      location: data.location,
      employmentType: data.employmentType,
      experienceRequired: data.experienceRequired,
      salaryRange: data.salaryRange,
      requiredSkills: data.requiredSkills.split(',').map((s) => s.trim()).filter(Boolean),
      deadline: data.deadline,
      applicantsCount: 0,
      shortlistedCount: 0,
      status: 'Active',
      description: data.description,
      postedDate: new Date().toISOString().split('T')[0],
    };
    setJobs((prev) => [newJob, ...prev]);
    setCreateOpen(false);
    reset();
    toast({
      title: 'Job Posted Successfully',
      description: `${newJob.title} is now live.`,
      type: 'success',
    });
  };

  const filteredJobs = jobs.filter(
    (j) =>
      j.title.toLowerCase().includes(search.toLowerCase()) ||
      j.department.toLowerCase().includes(search.toLowerCase()) ||
      j.requiredSkills.some((s) => s.toLowerCase().includes(search.toLowerCase()))
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Job Openings</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Create, manage, and track open requisitions across departments.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <div className="flex rounded-lg border border-[#30363D] bg-[#161B22] p-0.5">
            <button
              onClick={() => setViewMode('grid')}
              className={`p-1.5 rounded-md cursor-pointer ${
                viewMode === 'grid' ? 'bg-[#6366F1] text-white' : 'text-[#9CA3AF]'
              }`}
              title="Grid View"
            >
              <LayoutGrid className="h-4 w-4" />
            </button>
            <button
              onClick={() => setViewMode('table')}
              className={`p-1.5 rounded-md cursor-pointer ${
                viewMode === 'table' ? 'bg-[#6366F1] text-white' : 'text-[#9CA3AF]'
              }`}
              title="Table View"
            >
              <List className="h-4 w-4" />
            </button>
          </div>
          <Button onClick={() => setCreateOpen(true)}>
            <Plus className="h-4 w-4" />
            Create Job
          </Button>
        </div>
      </div>

      {/* Search */}
      <div className="relative max-w-md">
        <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#9CA3AF]" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search jobs by title, department, or skill..."
          className="w-full rounded-lg border border-[#30363D] bg-[#161B22] pl-9 pr-3 py-2 text-sm text-[#F9FAFB] placeholder-[#9CA3AF] focus:border-[#6366F1] focus:outline-none"
        />
      </div>

      {viewMode === 'grid' ? (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {filteredJobs.map((job) => (
            <Card key={job.id} className="flex flex-col justify-between hover:border-[#6366F1]/40 transition-colors">
              <CardContent className="p-5 space-y-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="text-[11px] font-medium text-[#6366F1] uppercase tracking-wider">
                      {job.department}
                    </span>
                    <h3 className="text-base font-semibold text-[#F9FAFB] mt-0.5">{job.title}</h3>
                  </div>
                  <Badge variant={statusVariant[job.status]}>{job.status}</Badge>
                </div>

                <p className="text-xs text-[#9CA3AF] line-clamp-2">{job.description}</p>

                <div className="grid grid-cols-2 gap-2 text-xs text-[#9CA3AF]">
                  <span className="flex items-center gap-1.5">
                    <MapPin className="h-3.5 w-3.5 text-[#6366F1]" /> {job.location}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <Clock className="h-3.5 w-3.5 text-[#6366F1]" /> {job.experienceRequired}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <DollarSign className="h-3.5 w-3.5 text-[#22C55E]" /> {job.salaryRange}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <Users className="h-3.5 w-3.5 text-[#8B5CF6]" /> {job.applicantsCount} applicants
                  </span>
                </div>

                <div className="flex flex-wrap gap-1.5">
                  {job.requiredSkills.slice(0, 4).map((skill) => (
                    <span
                      key={skill}
                      className="rounded bg-[#0D1117] px-2 py-0.5 text-[11px] text-[#9CA3AF] border border-[#30363D]"
                    >
                      {skill}
                    </span>
                  ))}
                </div>

                <div className="pt-3 border-t border-[#30363D] flex items-center justify-between text-xs text-[#9CA3AF]">
                  <span>Deadline: {job.deadline}</span>
                  <span>{job.employmentType}</span>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      ) : (
        <Card className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#30363D] bg-[#0D1117]/60 text-[11px] font-semibold uppercase tracking-wider text-[#9CA3AF]">
                  <th className="py-3 px-4">Role</th>
                  <th className="py-3 px-4">Department</th>
                  <th className="py-3 px-4">Location</th>
                  <th className="py-3 px-4">Salary</th>
                  <th className="py-3 px-4">Applicants</th>
                  <th className="py-3 px-4">Deadline</th>
                  <th className="py-3 px-4">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#30363D]/70 text-sm">
                {filteredJobs.map((job) => (
                  <tr key={job.id} className="hover:bg-[#1F2937]/40">
                    <td className="py-3 px-4 font-medium text-[#F9FAFB]">{job.title}</td>
                    <td className="py-3 px-4 text-xs text-[#9CA3AF]">{job.department}</td>
                    <td className="py-3 px-4 text-xs text-[#9CA3AF]">{job.location}</td>
                    <td className="py-3 px-4 text-xs text-[#F9FAFB]">{job.salaryRange}</td>
                    <td className="py-3 px-4 text-xs text-[#F9FAFB]">{job.applicantsCount}</td>
                    <td className="py-3 px-4 text-xs text-[#9CA3AF]">{job.deadline}</td>
                    <td className="py-3 px-4">
                      <Badge variant={statusVariant[job.status]}>{job.status}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {/* Create Job Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create New Job Opening"
        description="Fill in the role details to publish a new requisition."
        maxWidth="lg"
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Job Title</label>
              <input
                {...register('title')}
                placeholder="e.g. Senior React Engineer"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
              {errors.title && <p className="text-[11px] text-[#EF4444] mt-1">{errors.title.message}</p>}
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Department</label>
              <input
                {...register('department')}
                placeholder="e.g. Engineering"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
              {errors.department && <p className="text-[11px] text-[#EF4444] mt-1">{errors.department.message}</p>}
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Location</label>
              <input
                {...register('location')}
                placeholder="e.g. Remote (US/EU)"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
              {errors.location && <p className="text-[11px] text-[#EF4444] mt-1">{errors.location.message}</p>}
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Employment Type</label>
              <select
                {...register('employmentType')}
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              >
                <option value="Full-time">Full-time</option>
                <option value="Part-time">Part-time</option>
                <option value="Contract">Contract</option>
                <option value="Internship">Internship</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Experience</label>
              <input
                {...register('experienceRequired')}
                placeholder="e.g. 4+ years"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Salary Range</label>
              <input
                {...register('salaryRange')}
                placeholder="e.g. $130,000 - $160,000"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">
                Required Skills (comma-separated)
              </label>
              <input
                {...register('requiredSkills')}
                placeholder="React, TypeScript, Node.js"
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Deadline</label>
              <input
                type="date"
                {...register('deadline')}
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Description</label>
            <textarea
              {...register('description')}
              rows={3}
              placeholder="Describe the role, responsibilities, and team..."
              className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            />
            {errors.description && <p className="text-[11px] text-[#EF4444] mt-1">{errors.description.message}</p>}
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Publish Job</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
