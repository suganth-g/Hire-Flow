import React, { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Search,
  FileText,
  Eye,
  MapPin,
  Briefcase,
  Mail,
  Phone,
  MoreVertical,
  CheckCircle,
  XCircle,
  Calendar,
  ChevronLeft,
  ChevronRight,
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

const statusStageStep: Record<CandidateStatus, { step: number; color: string }> = {
  Applied: { step: 1, color: 'bg-indigo-600' },
  Shortlisted: { step: 2, color: 'bg-blue-600' },
  'Assessment Pending': { step: 3, color: 'bg-amber-500' },
  'Interview Scheduled': { step: 4, color: 'bg-sky-600' },
  Selected: { step: 5, color: 'bg-emerald-600' },
  Rejected: { step: 1, color: 'bg-red-500' },
  'On Hold': { step: 2, color: 'bg-amber-500' },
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
  const navigate = useNavigate();
  const [candidates, setCandidates] = useState<Candidate[]>(mockCandidates);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('All');
  const [expFilter, setExpFilter] = useState<string>('All');
  const [page, setPage] = useState(1);
  const [perPage, setPerPage] = useState(8);
  const [openMenuId, setOpenMenuId] = useState<string | null>(null);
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

  const totalPages = Math.max(1, Math.ceil(filtered.length / perPage));
  const paginated = filtered.slice((page - 1) * perPage, page * perPage);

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
          <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Recruitment</p>
          <div className="flex items-center gap-3 mt-1">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidates</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-700">
              {filtered.length}
            </span>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => navigate('/pipeline')}>
            Pipeline View
          </Button>
        </div>
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
            <div className="relative md:col-span-2">
              <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(1);
                }}
                placeholder="Search by name, role, or skill (e.g. React, Go)..."
                className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-10 pr-3 py-2 text-sm text-slate-900 placeholder-slate-400 focus:bg-white focus:border-blue-500 focus:outline-none"
              />
            </div>

            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(1);
              }}
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700 focus:border-blue-500 focus:outline-none"
            >
              <option value="All">All Statuses</option>
              {allStatuses.map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>

            <select
              value={expFilter}
              onChange={(e) => {
                setExpFilter(e.target.value);
                setPage(1);
              }}
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700 focus:border-blue-500 focus:outline-none"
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
        <Card className="overflow-visible">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="py-3.5 px-5">Candidate Name</th>
                  <th className="py-3.5 px-4">Stages</th>
                  <th className="py-3.5 px-4">Position Applied</th>
                  <th className="py-3.5 px-4">Match</th>
                  <th className="py-3.5 px-4">Resume</th>
                  <th className="py-3.5 px-5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {paginated.map((c) => {
                  const stageInfo = statusStageStep[c.status];
                  return (
                    <tr key={c.id} className="hover:bg-slate-50/80 transition-colors">
                      <td className="py-3.5 px-5">
                        <div className="flex items-center gap-3">
                          <Avatar name={c.name} size="sm" />
                          <div>
                            <p className="font-semibold text-slate-900">{c.name}</p>
                            <p className="text-xs text-slate-500">{c.location} • {c.experienceYears} yrs</p>
                          </div>
                        </div>
                      </td>
                      <td className="py-3.5 px-4">
                        <div className="space-y-1">
                          <span className="text-xs font-medium text-slate-700 block">{c.status}</span>
                          <div className="flex items-center gap-1">
                            {[1, 2, 3, 4, 5].map((n) => (
                              <span
                                key={n}
                                className={`inline-flex items-center justify-center w-4 h-4 rounded text-[10px] font-bold ${
                                  n <= stageInfo.step
                                    ? `${stageInfo.color} text-white`
                                    : 'bg-slate-100 text-slate-400'
                                }`}
                              >
                                {n}
                              </span>
                            ))}
                          </div>
                        </div>
                      </td>
                      <td className="py-3.5 px-4 text-xs font-medium text-slate-700">{c.appliedJobTitle}</td>
                      <td className="py-3.5 px-4">
                        <span className="text-xs font-semibold text-emerald-600">{c.matchScore}%</span>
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
                            className="inline-flex items-center gap-1 text-xs font-medium text-blue-600 hover:underline cursor-pointer"
                          >
                            <FileText className="h-3.5 w-3.5" />
                            PDF
                          </button>
                        ) : (
                          <span className="text-xs text-slate-400">Missing</span>
                        )}
                      </td>
                      <td className="py-3.5 px-5 text-right relative">
                        <button
                          onClick={() => setOpenMenuId(openMenuId === c.id ? null : c.id)}
                          aria-label={`Actions for ${c.name}`}
                          className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
                        >
                          <MoreVertical className="h-4 w-4" />
                        </button>
                        {openMenuId === c.id && (
                          <div className="absolute right-5 top-11 z-40 w-48 rounded-2xl border border-slate-200 bg-white shadow-lg p-1.5 text-left">
                            <button
                              onClick={() => {
                                setOpenMenuId(null);
                                setSelectedCandidate(c);
                              }}
                              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                            >
                              <Eye className="h-3.5 w-3.5 text-slate-400" /> View candidate
                            </button>
                            <button
                              onClick={() => {
                                setOpenMenuId(null);
                                updateStatus(c.id, 'Shortlisted');
                              }}
                              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-blue-600 hover:bg-blue-50 cursor-pointer"
                            >
                              <CheckCircle className="h-3.5 w-3.5" /> Shortlist
                            </button>
                            <button
                              onClick={() => {
                                setOpenMenuId(null);
                                navigate('/live-interviews');
                              }}
                              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                            >
                              <Calendar className="h-3.5 w-3.5 text-slate-400" /> Schedule interview
                            </button>
                            <button
                              onClick={() => {
                                setOpenMenuId(null);
                                updateStatus(c.id, 'Rejected');
                              }}
                              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-red-600 hover:bg-red-50 cursor-pointer"
                            >
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Pagination Bar */}
          <div className="flex flex-wrap items-center justify-between gap-4 px-5 py-3.5 border-t border-slate-100 text-xs text-slate-500">
            <div className="flex items-center gap-2">
              <span>View</span>
              <select
                value={perPage}
                onChange={(e) => {
                  setPerPage(Number(e.target.value));
                  setPage(1);
                }}
                className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs text-slate-700"
              >
                <option value={5}>5</option>
                <option value={8}>8</option>
                <option value={15}>15</option>
              </select>
              <span>Candidates per page</span>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                onClick={() => setPage((p) => Math.max(1, p - 1))}
                disabled={page === 1}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg hover:bg-slate-100 disabled:opacity-40 cursor-pointer"
              >
                <ChevronLeft className="h-3.5 w-3.5" /> Previous
              </button>
              {Array.from({ length: totalPages }).map((_, i) => (
                <button
                  key={i}
                  onClick={() => setPage(i + 1)}
                  className={`w-7 h-7 rounded-full text-xs font-semibold cursor-pointer ${
                    page === i + 1 ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100'
                  }`}
                >
                  {i + 1}
                </button>
              ))}
              <button
                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                disabled={page === totalPages}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg hover:bg-slate-100 disabled:opacity-40 cursor-pointer"
              >
                Next <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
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
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 p-4 border border-slate-200">
              <div className="flex items-center gap-3">
                <Avatar name={selectedCandidate.name} size="lg" />
                <div>
                  <p className="text-sm font-semibold text-slate-900">{selectedCandidate.name}</p>
                  <p className="text-xs text-slate-500 flex items-center gap-2 mt-0.5">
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

            <p className="text-sm text-slate-600 leading-relaxed">{selectedCandidate.summary}</p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div className="flex items-center gap-2 rounded-xl bg-slate-50 p-3 border border-slate-200">
                <Mail className="h-4 w-4 text-blue-600" />
                <span className="text-slate-800">{selectedCandidate.email}</span>
              </div>
              <div className="flex items-center gap-2 rounded-xl bg-slate-50 p-3 border border-slate-200">
                <Phone className="h-4 w-4 text-blue-600" />
                <span className="text-slate-800">{selectedCandidate.phone}</span>
              </div>
            </div>

            <div>
              <p className="text-xs font-semibold text-slate-900 mb-2">Skills</p>
              <div className="flex flex-wrap gap-1.5">
                {selectedCandidate.skills.map((s) => (
                  <Badge key={s} variant="outline">{s}</Badge>
                ))}
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-3 border-t border-slate-100">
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
