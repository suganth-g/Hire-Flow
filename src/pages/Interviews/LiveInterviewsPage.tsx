import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { interviewsApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Video, Plus, Calendar, Users, XCircle, MessageSquare } from 'lucide-react';

export const LiveInterviewsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [showCreate, setShowCreate] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [scheduledAt, setScheduledAt] = useState('');
  const [participantEmail, setParticipantEmail] = useState('');
  const [notesMap, setNotesMap] = useState<Record<number, string>>({});

  const { data: interviews = [], isLoading } = useQuery({
    queryKey: ['interviews', statusFilter],
    queryFn: () => interviewsApi.list(statusFilter === 'ALL' ? undefined : statusFilter),
  });

  const createMutation = useMutation({
    mutationFn: () =>
      interviewsApi.create({
        title,
        description,
        scheduledAt: new Date(scheduledAt).toISOString(),
        durationMinutes: 45,
        participants: participantEmail
          ? [{ email: participantEmail, role: 'CANDIDATE' }]
          : [],
      }),
    onSuccess: (created) => {
      toast({ title: `Interview scheduled! Room ID: ${created.roomId}`, type: 'success' });
      setShowCreate(false);
      setTitle('');
      setDescription('');
      setParticipantEmail('');
      queryClient.invalidateQueries({ queryKey: ['interviews'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
    },
    onError: () => toast({ title: 'Failed to schedule interview', type: 'error' }),
  });

  const cancelMutation = useMutation({
    mutationFn: (id: number) => interviewsApi.cancel(id),
    onSuccess: () => {
      toast({ title: 'Interview cancelled', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['interviews'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });

  const saveNotesMutation = useMutation({
    mutationFn: ({ id, notes }: { id: number; notes: string }) =>
      interviewsApi.update(id, { meetingNotes: notes }),
    onSuccess: () => {
      toast({ title: 'Interview notes saved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['interviews'] });
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-zinc-100">Interview Rooms &amp; Scheduling</h1>
          <p className="text-sm text-zinc-400 mt-1">
            Manage interview rooms, participants, and evaluation notes (WebRTC video/audio planned for Phase 3)
          </p>
        </div>
        <button
          onClick={() => setShowCreate((v) => !v)}
          className="px-4 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-sm font-medium text-white flex items-center gap-2 self-start"
        >
          <Plus className="w-4 h-4" /> Schedule Interview
        </button>
      </div>

      {showCreate && (
        <div className="p-6 rounded-xl bg-zinc-900/80 border border-zinc-800 space-y-4">
          <h2 className="text-lg font-semibold text-zinc-100">New Interview Room</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <input
              type="text"
              placeholder="Interview Title (e.g., Backend System Design)"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
            <input
              type="datetime-local"
              value={scheduledAt}
              onChange={(e) => setScheduledAt(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
            <input
              type="email"
              placeholder="Candidate Email (optional)"
              value={participantEmail}
              onChange={(e) => setParticipantEmail(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
            <input
              type="text"
              placeholder="Description / Agenda"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              onClick={() => setShowCreate(false)}
              className="px-4 py-2 rounded-lg bg-zinc-800 text-zinc-300 text-sm"
            >
              Cancel
            </button>
            <button
              onClick={() => createMutation.mutate()}
              disabled={!title || !scheduledAt || createMutation.isPending}
              className="px-4 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white text-sm font-medium"
            >
              {createMutation.isPending ? 'Creating...' : 'Create Room'}
            </button>
          </div>
        </div>
      )}

      <div className="flex gap-2">
        {['ALL', 'SCHEDULED', 'COMPLETED', 'CANCELLED'].map((st) => (
          <button
            key={st}
            onClick={() => setStatusFilter(st)}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
              statusFilter === st
                ? 'bg-indigo-600 text-white border-indigo-500'
                : 'bg-zinc-900 text-zinc-400 border-zinc-800 hover:text-zinc-200'
            }`}
          >
            {st}
          </button>
        ))}
      </div>

      {isLoading ? (
        <div className="h-32 rounded-xl bg-zinc-900/60 border border-zinc-800 animate-pulse" />
      ) : interviews.length === 0 ? (
        <div className="p-8 rounded-xl bg-zinc-900/70 border border-zinc-800 text-center text-zinc-400 text-sm">
          No interviews found. Schedule one above to generate a unique room ID.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {interviews.map((interview) => (
            <div
              key={interview.id}
              className="p-5 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-4"
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <Video className="w-4 h-4 text-indigo-400" />
                    <h3 className="font-semibold text-zinc-100">{interview.title}</h3>
                  </div>
                  <p className="text-xs text-zinc-400 mt-1">
                    Room ID: <code className="text-indigo-400">{interview.roomId}</code>
                  </p>
                </div>
                <span className="text-xs px-2.5 py-1 rounded-full bg-zinc-800 text-zinc-300">
                  {interview.status}
                </span>
              </div>

              <div className="flex items-center gap-4 text-xs text-zinc-400">
                <span className="flex items-center gap-1">
                  <Calendar className="w-3.5 h-3.5" />
                  {new Date(interview.scheduledAt).toLocaleString()}
                </span>
                <span className="flex items-center gap-1">
                  <Users className="w-3.5 h-3.5" />
                  {interview.participants.length} participant(s)
                </span>
              </div>

              <div className="space-y-2">
                <label className="text-xs text-zinc-400 flex items-center gap-1">
                  <MessageSquare className="w-3.5 h-3.5" /> Interview Notes
                </label>
                <textarea
                  rows={2}
                  value={notesMap[interview.id] ?? interview.meetingNotes ?? ''}
                  onChange={(e) =>
                    setNotesMap((prev) => ({ ...prev, [interview.id]: e.target.value }))
                  }
                  placeholder="Add technical evaluation notes..."
                  className="w-full p-2.5 rounded-lg bg-zinc-950 border border-zinc-800 text-xs text-zinc-200"
                />
                <div className="flex justify-between items-center">
                  <button
                    onClick={() =>
                      saveNotesMutation.mutate({
                        id: interview.id,
                        notes: notesMap[interview.id] ?? interview.meetingNotes ?? '',
                      })
                    }
                    className="px-3 py-1.5 rounded-lg bg-zinc-800 hover:bg-zinc-700 text-xs text-zinc-200"
                  >
                    Save Notes
                  </button>
                  {interview.status === 'SCHEDULED' && (
                    <button
                      onClick={() => cancelMutation.mutate(interview.id)}
                      className="px-3 py-1.5 rounded-lg bg-rose-500/10 hover:bg-rose-500/20 text-xs text-rose-400 flex items-center gap-1"
                    >
                      <XCircle className="w-3.5 h-3.5" /> Cancel
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
