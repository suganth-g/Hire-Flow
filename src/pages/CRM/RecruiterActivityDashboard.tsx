import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckSquare, Plus, CheckCircle2, Clock } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const RecruiterActivityDashboard: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [dateWindowDays, setDateWindowDays] = useState<number>(30);
  const [referenceNowMs] = useState(() => Date.now());

  const [candId, setCandId] = useState('');
  const [taskKind, setTaskKind] = useState('FOLLOW_UP');
  const [title, setTitle] = useState('');
  const [priority, setPriority] = useState('HIGH');

  const { data: tasks = [], isLoading } = useQuery({
    queryKey: ['phase19-tasks', statusFilter],
    queryFn: () => crmApi.listTasks({ status: statusFilter }),
  });

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-tasks'],
    queryFn: () => crmApi.listCandidates({ size: 25 }),
  });

  const createMutation = useMutation({
    mutationFn: () => crmApi.createTask({
      candidateProfileId: candId ? Number(candId) : undefined,
      taskKind,
      title,
      priority,
    }),
    onSuccess: () => {
      toast({ title: 'Follow-up task & reminder scheduled', type: 'success' });
      setTitle('');
      queryClient.invalidateQueries({ queryKey: ['phase19-tasks'] });
    },
  });

  const completeMutation = useMutation({
    mutationFn: (id: number) => crmApi.completeTask(id),
    onSuccess: () => {
      toast({ title: 'Task marked complete & logged on candidate timeline', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-tasks'] });
    },
  });

  const filteredTasks = useMemo(() => {
    const cutoff = referenceNowMs - dateWindowDays * 86400000;
    return tasks.filter((t) => new Date(t.createdAt).getTime() >= cutoff);
  }, [tasks, dateWindowDays, referenceNowMs]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Recruiter Activity & Productivity</h1>
          <p className="text-sm text-slate-500 mt-1">
            Manage candidate follow-ups, scheduled reminders, and hiring coordination tasks across pipelines.
          </p>
        </div>
        <div className="flex gap-2">
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs bg-white">
            <option value="ALL">ALL STATUSES</option>
            <option value="PENDING">PENDING</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <select value={dateWindowDays} onChange={(e) => setDateWindowDays(Number(e.target.value))} className="rounded-xl border border-slate-200 px-3 py-2 text-xs bg-white">
            <option value={7}>Last 7 Days</option>
            <option value={30}>Last 30 Days</option>
            <option value={90}>Last 90 Days</option>
          </select>
        </div>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <CheckSquare className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Schedule Follow-up Task / Reminder</h2>
          </div>
        </CardHeader>
        <CardContent className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          <select value={candId} onChange={(e) => setCandId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            <option value="">General Recruiter Task</option>
            {(candidatesPage?.content || []).map((c) => <option key={c.id} value={String(c.id)}>{c.fullName}</option>)}
          </select>
          <select value={taskKind} onChange={(e) => setTaskKind(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            <option value="FOLLOW_UP">FOLLOW_UP</option>
            <option value="REMINDER">REMINDER</option>
            <option value="TASK">TASK</option>
          </select>
          <select value={priority} onChange={(e) => setPriority(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            <option value="HIGH">Priority: HIGH</option>
            <option value="MEDIUM">Priority: MEDIUM</option>
            <option value="LOW">Priority: LOW</option>
          </select>
          <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Follow-up action title..." className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <Button size="sm" disabled={!title.trim() || createMutation.isPending} onClick={() => createMutation.mutate()}>
            <Plus className="h-4 w-4" /> Create Task
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Tasks & Upcoming Reminders</h2>
          <Badge variant="outline">{filteredTasks.length} items</Badge>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {isLoading ? (
            <p className="p-6 text-sm text-slate-500">Loading tasks...</p>
          ) : filteredTasks.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No tasks in this date range.</p>
          ) : (
            filteredTasks.map((t) => (
              <div key={t.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{t.title}</span>
                    <Badge variant={t.status === 'COMPLETED' ? 'success' : 'warning'}>{t.status}</Badge>
                    <Badge variant="outline">{t.taskKind} • {t.priority}</Badge>
                  </div>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {t.candidateName ? `Candidate: ${t.candidateName} • ` : ''}Assignee: {t.assignedToEmail}
                    {t.dueAt ? ` • Due: ${new Date(t.dueAt).toLocaleString()}` : ''}
                  </p>
                </div>
                {t.status === 'PENDING' ? (
                  <Button size="sm" variant="success" onClick={() => completeMutation.mutate(t.id)}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Complete
                  </Button>
                ) : (
                  <span className="text-xs text-emerald-700 flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5" /> Done
                  </span>
                )}
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
