import React, { useState, useMemo } from 'react';
import {
  Search,
  FileText,
  CheckCircle,
  XCircle,
  Eye,
  MapPin,
  Briefcase,
  Mail,
  Phone,
} from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Avatar } from '@/components/common/Avatar';
import { Modal } from '@/components/common/Modal';
import { EmptyState } from '@/components/common/EmptyState';
import { useToast } from '@/components/common/Toast';
import { mockCandidates } from '@/data/mockCandidates';
import type { Candidate, CandidateStatus } from '@/types';

const statusVariantMap: Record<
  CandidateStatus,
  'default' | 'primary' | 'secondary' | 'success' | 'warning' | 'error'
> = {
  Applied: 'default',
  Shortlisted: 'primary',
  'Assessment Pending': 'warning',
  'Interview Scheduled': 'secondary',
  Selected: 'success',
  Rejected: 'error',
  'On Hold': 'warning',
};

const allStatuses: CandidateStatus[] = [
  'Applied',
  'Shortlisted',
  'Assessment Pending',
  'Interview Scheduled',
  'Selected',
  'Rejected',
  'On Hold',
];

export const CandidatesPage: React.FC = () => {
  const [candidates, setCandidates] = useState<Candidate[]>(mockCandidates);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('All');
  const [expFilter, setExpFilter] = useState<string>('All');
  const [selectedCandidate, setSelectedCandidate] = useState<Candidate | null>(null);
  const { toast } = useToast();

  const filtered = useMemo(() => {
    return candidates.filter((c) => {
      const matchesSearch =
        c.name.toLowerCase().includes(search.toLowerCase()) ||
        c.role.toLowerCase().includes(search.toLowerCase()) ||
        c.skills.some((s) => s.toLowerCase().includes(search.toLowerCase()));

      const matchesStatus = statusFilter === 'All' || c.status === statusFilter;

      const matchesExp =
        expFilter === 'All' ||
        (expFilter === '0-3' && c.experienceYears <= 3) ||
        (expFilter === '4-6' && c.experienceYears >= 4 && c.experienceYears <= 6) ||
        (expFilter === '7+' && c.experienceYears >= 7);

      return matchesSearch && matchesStatus && matchesExp;
    });
  }, [candidates, search, statusFilter, expFilter]);

  const updateStatus = (id: string, newStatus: CandidateStatus) => {
    setCandidates((prev) =>
      prev.map((c) => (c.id === id ? { ...c, status: newStatus } : c))
    );
    const target = candidates.find((c) => c.id === id);
    toast({
      title: `Candidate ${newStatus}`,
      description: `${target?.name ?? 'Candidate'} moved to ${newStatus}.`,
      type: newStatus === 'Rejected' ? 'error' : 'success',
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Candidates</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Review applicants, filter by skills & experience, and manage hiring stages.
          </p>
        </div>
        <Badge variant="primary" className="self-start sm:self-auto">
          {filtered.length} Candidates
        </Badge>
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
            <div className="relative md:col-span-2">
              <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#9CA3AF]" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search by name, role, or skill (e.g. React, Go)..."
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] pl-9 pr-3 py-2 text-sm text-[#F9FAFB] placeholder-[#9CA3AF] focus:border-[#6366F1] focus:outline-none"
              />
            </div>

            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            >
              <option value="All">All Statuses</option>
              {allStatuses.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>

            <select
              value={expFilter}
              onChange={(e) => setExpFilter(e.target.value)}
              className="rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            >
              <option value="All">All Experience</option>
              <option value="0-3">0–3 Years</option>
              <option value="4-6">4–6 Years</option>
              <option value="7+">7+ Years</option>
            </select>
          </div>
        </CardContent>
      </Card>

      {/* Table */}
      {filtered.length === 0 ? (
        <EmptyState
          title="No candidates match your filters"
          description="Try adjusting your search query, status, or experience filter."
          actionLabel="Reset Filters"
          onAction={() => {
            setSearch('');
            setStatusFilter('All');
            setExpFilter('All');
          }}
        />
      ) : (
        <Card className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#30363D] bg-[#0D1117]/60 text-[11px] font-semibold uppercase tracking-wider text-[#9CA3AF]">
                  <th className="py-3.5 px-4">Candidate</th>
                  <th className="py-3.5 px-4">Applied Role</th>
                  <th className="py-3.5 px-4">Skills</th>
                  <th className="py-3.5 px-4">Exp</th>
                  <th className="py-3.5 px-4">Match</th>
                  <th className="py-3.5 px-4">Resume</th>
                  <th className="py-3.5 px-4">Status</th>
                  <th className="py-3.5 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#30363D]/70 text-sm">
                {filtered.map((c) => (
                  <tr key={c.id} className="hover:bg-[#1F2937]/40 transition-colors">
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-3">
                        <Avatar name={c.name} size="sm" />
                        <div>
                          <p className="font-medium text-[#F9FAFB]">{c.name}</p>
                          <p className="text-xs text-[#9CA3AF]">{c.location}</p>
                        </div>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-xs text-[#F9FAFB]">{c.appliedJobTitle}</td>
                    <td className="py-3.5 px-4">
                      <div className="flex flex-wrap gap-1 max-w-[220px]">
                        {c.skills.slice(0, 3).map((skill) => (
                          <span
                            key={skill}
                            className="rounded bg-[#1F2937] px-2 py-0.5 text-[11px] text-[#9CA3AF] border border-[#30363D]"
                          >
                            {skill}
                          </span>
                        ))}
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-xs text-[#9CA3AF]">{c.experienceYears} yrs</td>
                    <td className="py-3.5 px-4">
                      <span className="text-xs font-semibold text-[#22C55E]">{c.matchScore}%</span>
                    </td>
                    <td className="py-3.5 px-4">
                      {c.hasResume ? (
                        <button
                          onClick={() =>
                            toast({
                              title: 'Resume Preview',
                              description: `Opened ${c.resumeFileName}`,
                              type: 'info',
                            })
                          }
                          className="inline-flex items-center gap-1 text-xs text-[#6366F1] hover:underline cursor-pointer"
                        >
                          <FileText className="h-3.5 w-3.5" />
                          PDF
                        </button>
                      ) : (
                        <span className="text-xs text-[#9CA3AF]">Missing</span>
                      )}
                    </td>
                    <td className="py-3.5 px-4">
                      <Badge variant={statusVariantMap[c.status]}>{c.status}</Badge>
                    </td>
                    <td className="py-3.5 px-4 text-right">
                      <div className="inline-flex items-center gap-1">
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => setSelectedCandidate(c)}
                          title="View Profile"
                        >
                          <Eye className="h-3.5 w-3.5" />
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => updateStatus(c.id, 'Shortlisted')}
                          title="Shortlist"
                          className="text-[#22C55E] hover:bg-[#22C55E]/10"
                        >
                          <CheckCircle className="h-3.5 w-3.5" />
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => updateStatus(c.id, 'Rejected')}
                          title="Reject"
                          className="text-[#EF4444] hover:bg-[#EF4444]/10"
                        >
                          <XCircle className="h-3.5 w-3.5" />
                        </Button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {/* Candidate Profile Preview Modal */}
      <Modal
        open={!!selectedCandidate}
        onClose={() => setSelectedCandidate(null)}
        title={selectedCandidate?.name ?? ''}
        description={selectedCandidate?.role}
        maxWidth="lg"
      >
        {selectedCandidate && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-[#0D1117] p-4 border border-[#30363D]">
              <div className="flex items-center gap-3">
                <Avatar name={selectedCandidate.name} size="lg" />
                <div>
                  <p className="text-sm font-semibold text-[#F9FAFB]">{selectedCandidate.name}</p>
                  <p className="text-xs text-[#9CA3AF] flex items-center gap-2 mt-0.5">
                    <MapPin className="h-3 w-3" /> {selectedCandidate.location}
                    <span>•</span>
                    <Briefcase className="h-3 w-3" /> {selectedCandidate.experienceYears} yrs exp
                  </p>
                </div>
              </div>
              <Badge variant={statusVariantMap[selectedCandidate.status]}>
                {selectedCandidate.status}
              </Badge>
            </div>

            <p className="text-sm text-[#9CA3AF] leading-relaxed">{selectedCandidate.summary}</p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div className="flex items-center gap-2 rounded-lg bg-[#0D1117] p-3 border border-[#30363D]">
                <Mail className="h-4 w-4 text-[#6366F1]" />
                <span className="text-[#F9FAFB]">{selectedCandidate.email}</span>
              </div>
              <div className="flex items-center gap-2 rounded-lg bg-[#0D1117] p-3 border border-[#30363D]">
                <Phone className="h-4 w-4 text-[#6366F1]" />
                <span className="text-[#F9FAFB]">{selectedCandidate.phone}</span>
              </div>
            </div>

            <div>
              <p className="text-xs font-semibold text-[#F9FAFB] mb-2">Skills</p>
              <div className="flex flex-wrap gap-1.5">
                {selectedCandidate.skills.map((s) => (
                  <Badge key={s} variant="outline">
                    {s}
                  </Badge>
                ))}
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-3 border-t border-[#30363D]">
              <Button
                variant="danger"
                size="sm"
                onClick={() => {
                  updateStatus(selectedCandidate.id, 'Rejected');
                  setSelectedCandidate(null);
                }}
              >
                Reject
              </Button>
              <Button
                variant="success"
                size="sm"
                onClick={() => {
                  updateStatus(selectedCandidate.id, 'Shortlisted');
                  setSelectedCandidate(null);
                }}
              >
                Shortlist Candidate
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};
