import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Layers, Plus, Search, Archive, Users } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

const STANDARD_CATEGORIES = [
  'ALL', 'SOFTWARE_ENGINEERING', 'JAVA_DEVELOPMENT', 'FRONTEND_DEVELOPMENT', 'BACKEND_DEVELOPMENT',
  'DATA_ENGINEERING', 'AI_ML', 'CYBERSECURITY', 'PRODUCT_MANAGEMENT', 'UI_UX_DESIGN', 'LEADERSHIP', 'INTERNSHIPS', 'GENERAL_TALENT',
];

export const TalentPoolManagementPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [createOpen, setCreateOpen] = useState(false);

  const [name, setName] = useState('');
  const [category, setCategory] = useState('SOFTWARE_ENGINEERING');
  const [customCategory, setCustomCategory] = useState(false);
  const [customCategoryInput, setCustomCategoryInput] = useState('');
  const [description, setDescription] = useState('');
  const [tags, setTags] = useState('');
  const [visibility, setVisibility] = useState('TEAM');

  const { data: pools = [], isLoading } = useQuery({
    queryKey: ['phase19-pools', search, categoryFilter],
    queryFn: () => crmApi.listPools({ search, category: categoryFilter }),
  });

  const createMutation = useMutation({
    mutationFn: () => crmApi.createPool({
      name,
      category: customCategory && customCategoryInput.trim() ? customCategoryInput : category,
      customCategory,
      description,
      tags,
      visibility,
      allowedRoles: ['ORG_ADMIN', 'RECRUITER', 'HIRING_MANAGER'],
    }),
    onSuccess: (created) => {
      toast({ title: `Talent pool '${created.name}' created`, type: 'success' });
      setCreateOpen(false);
      setName('');
      queryClient.invalidateQueries({ queryKey: ['phase19-pools'] });
    },
  });

  const archiveMutation = useMutation({
    mutationFn: (id: number) => crmApi.archivePool(id),
    onSuccess: () => {
      toast({ title: 'Talent pool archived', type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase19-pools'] });
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Talent Pools</h1>
          <p className="text-sm text-slate-500 mt-1">
            Segment passive talent benches by engineering stack, custom categories, visibility rules, and recruiter owners.
          </p>
        </div>
        <Button onClick={() => setCreateOpen(true)}>
          <Plus className="h-4 w-4" /> Create Talent Pool
        </Button>
      </div>

      <Card>
        <CardContent className="p-4 flex flex-col sm:flex-row gap-3 items-center justify-between">
          <div className="relative w-full sm:max-w-sm">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search pools..." className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm" />
          </div>
          <select value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs bg-white">
            {STANDARD_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
        </CardContent>
      </Card>

      {isLoading ? (
        <div className="h-40 rounded-2xl border border-slate-200 bg-white animate-pulse" />
      ) : pools.length === 0 ? (
        <Card><CardContent className="p-8 text-center text-sm text-slate-500">No talent pools found.</CardContent></Card>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {pools.map((pool) => (
            <Card key={pool.id} className="hover:border-blue-300 transition-colors">
              <CardContent className="p-5 flex flex-col justify-between h-full gap-4">
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Layers className="h-4 w-4 text-blue-600 shrink-0" />
                      <h3 className="text-base font-semibold text-slate-900">{pool.name}</h3>
                    </div>
                    <Badge variant={pool.status === 'ACTIVE' ? 'success' : 'default'}>{pool.status}</Badge>
                  </div>
                  <p className="text-xs text-slate-500 line-clamp-2">{pool.description || 'No description'}</p>
                  <div className="flex flex-wrap gap-1.5 text-[11px]">
                    <Badge variant="outline">{pool.category}</Badge>
                    <Badge variant="outline">{pool.visibility}</Badge>
                  </div>
                </div>
                <div className="flex items-center justify-between pt-3 border-t border-slate-100">
                  <span className="text-xs font-medium text-slate-700 flex items-center gap-1">
                    <Users className="h-3.5 w-3.5 text-slate-400" /> {pool.memberCount} member(s)
                  </span>
                  <div className="flex gap-1.5">
                    <Button size="sm" variant="outline" onClick={() => navigate(`/crm/pools/${pool.id}`)}>Manage</Button>
                    {pool.status === 'ACTIVE' && (
                      <Button size="sm" variant="ghost" onClick={() => archiveMutation.mutate(pool.id)} title="Archive">
                        <Archive className="h-3.5 w-3.5 text-slate-400" />
                      </Button>
                    )}
                  </div>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Talent Pool">
        <div className="space-y-3">
          <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Pool name *" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
            <input type="checkbox" checked={customCategory} onChange={(e) => setCustomCategory(e.target.checked)} />
            Use custom organization category
          </label>
          {customCategory ? (
            <input value={customCategoryInput} onChange={(e) => setCustomCategoryInput(e.target.value)} placeholder="Custom category name" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          ) : (
            <select value={category} onChange={(e) => setCategory(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
              {STANDARD_CATEGORIES.filter((c) => c !== 'ALL').map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
          )}
          <select value={visibility} onChange={(e) => setVisibility(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="TEAM">TEAM (Recruiters & Hiring Managers)</option>
            <option value="ORG_WIDE">ORG_WIDE</option>
            <option value="PRIVATE">PRIVATE (Owner Only)</option>
          </select>
          <input value={tags} onChange={(e) => setTags(e.target.value)} placeholder="Tags (comma-separated)" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs" />
          <textarea value={description} onChange={(e) => setDescription(e.target.value)} rows={2} placeholder="Pool focus and criteria..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button onClick={() => createMutation.mutate()} disabled={!name.trim() || createMutation.isPending}>Create Pool</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
