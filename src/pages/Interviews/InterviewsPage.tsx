import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Calendar, Clock, Video, Plus, Users } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { interviewsApi } from '@/services/hireflowApi';

export const InterviewsPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [participantEmail, setParticipantEmail] = useState('');
  const [scheduledAt, setScheduledAt] = useState('');

  const { data: interviews = [], isLoading } = useQuery({
    queryKey: ['interviews-schedule'],
    queryFn: () => interviewsApi.list(),
  });

  const scheduleMutation = useMutation({
    mutationFn: () =>
      interviewsApi.create({
        title,
        description,
        scheduledAt: new Date(scheduledAt).toISOString(),
        durationMinutes: 45,
        participants: participantEmail ? [{ email: participantEmail, role: 'CANDIDATE' }] : [],
      }),
    onSuccess: (created) => {
      toast({ title: 'Interview Scheduled', description: `Room ID: ${created.roomId}`, type: 'success' });
      setModalOpen(false);
      setTitle('');
      setDescription('');
      setParticipantEmail('');
      queryClient.invalidateQueries({ queryKey: ['interviews-schedule'] });
    },
    onError: () => toast({ title: 'Failed to schedule interview', type: 'error' }),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Interview Schedule</h1>
          <p className="text-sm text-slate-500 mt-1">
            Schedule interviews persisted in PostgreSQL and launch real-time video rooms.
          </p>
        </div>
        <Button onClick={() => setModalOpen(true)}>
          <Plus className="h-4 w-4" />
          Schedule Interview
        </Button>
      </div>

      {isLoading ? (
        <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
      ) : interviews.length === 0 ? (
        <Card>
          <CardContent className="p-8 text-center text-sm text-slate-500">
            No interviews scheduled yet. Click &quot;Schedule Interview&quot; to create one.
          </CardContent>
        </Card>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {interviews.map((item) => (
            <Card key={item.id} className="hover:border-blue-300 transition-colors">
              <CardContent className="p-5 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="text-base font-semibold text-slate-900">{item.title}</h3>
                    <p className="text-xs text-slate-500">Room: <code className="text-blue-600">{item.roomId}</code></p>
                  </div>
                  <Badge variant={item.status === 'COMPLETED' ? 'success' : 'primary'}>{item.status}</Badge>
                </div>

                {item.description && <p className="text-xs text-slate-600">{item.description}</p>}

                <div className="grid grid-cols-2 gap-2 text-xs text-slate-500">
                  <span className="flex items-center gap-1.5">
                    <Calendar className="h-3.5 w-3.5" /> {new Date(item.scheduledAt).toLocaleDateString()}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <Clock className="h-3.5 w-3.5" /> {new Date(item.scheduledAt).toLocaleTimeString()} ({item.durationMinutes}m)
                  </span>
                  <span className="flex items-center gap-1.5 col-span-2">
                    <Users className="h-3.5 w-3.5 text-emerald-600" /> {item.participants.length} participant(s)
                  </span>
                </div>

                <div className="pt-3 border-t border-slate-100 flex items-center justify-end">
                  <Button size="sm" variant="secondary" onClick={() => navigate('/live-interviews')}>
                    <Video className="h-3.5 w-3.5" />
                    Open Live Rooms
                  </Button>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Schedule New Interview"
        description="Assign participants, time slot, and auto-generate a room ID."
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            scheduleMutation.mutate();
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Interview Title</label>
            <input
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Backend Architecture Round"
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Candidate Email (optional)</label>
            <input
              type="email"
              value={participantEmail}
              onChange={(e) => setParticipantEmail(e.target.value)}
              placeholder="candidate@example.com"
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Scheduled Date &amp; Time</label>
            <input
              type="datetime-local"
              required
              value={scheduledAt}
              onChange={(e) => setScheduledAt(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Notes / Agenda</label>
            <input
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Topics & expectations"
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={!title || !scheduledAt || scheduleMutation.isPending}>
              Confirm Schedule
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
