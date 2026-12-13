import React, { useState } from 'react';
import { Calendar, Clock, Video, Plus, UserCheck } from 'lucide-react';
import { Card, CardContent } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { mockInterviews } from '@/data/mockInterviews';
import type { Interview, InterviewType } from '@/types';

const typeBadge: Record<InterviewType, 'primary' | 'secondary' | 'warning' | 'success'> = {
  Technical: 'primary',
  'System Design': 'secondary',
  Managerial: 'warning',
  HR: 'success',
};

export const InterviewsPage: React.FC = () => {
  const [interviews, setInterviews] = useState<Interview[]>(mockInterviews);
  const [modalOpen, setModalOpen] = useState(false);
  const [candidateName, setCandidateName] = useState('');
  const [interviewerName, setInterviewerName] = useState('');
  const [type, setType] = useState<InterviewType>('Technical');
  const [date, setDate] = useState('2026-12-10');
  const [time, setTime] = useState('11:00 AM');
  const { toast } = useToast();

  const handleSchedule = (e: React.FormEvent) => {
    e.preventDefault();
    if (!candidateName.trim() || !interviewerName.trim()) return;
    const item: Interview = {
      id: `int-${Date.now()}`,
      candidateId: 'cand-new',
      candidateName,
      candidateRole: 'Software Engineer',
      interviewerName,
      interviewerRole: 'Senior Interviewer',
      type,
      round: `${type} Interview`,
      date,
      time,
      durationMinutes: 60,
      status: 'Scheduled',
      meetingLink: 'https://meet.hireflow.ai/room/new',
    };
    setInterviews((prev) => [item, ...prev]);
    setModalOpen(false);
    setCandidateName('');
    setInterviewerName('');
    toast({
      title: 'Interview Scheduled',
      description: `${type} interview with ${item.candidateName} on ${date} at ${time}.`,
      type: 'success',
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F9FAFB]">Interview Schedule</h1>
          <p className="text-sm text-[#9CA3AF] mt-1">
            Manage upcoming technical, system design, managerial, and HR interviews.
          </p>
        </div>
        <Button onClick={() => setModalOpen(true)}>
          <Plus className="h-4 w-4" />
          Schedule Interview
        </Button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {interviews.map((item) => (
          <Card key={item.id} className="hover:border-[#6366F1]/40 transition-colors">
            <CardContent className="p-5 space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h3 className="text-base font-semibold text-[#F9FAFB]">{item.candidateName}</h3>
                  <p className="text-xs text-[#9CA3AF]">{item.candidateRole}</p>
                </div>
                <Badge variant={typeBadge[item.type]}>{item.type}</Badge>
              </div>

              <p className="text-xs font-medium text-[#6366F1]">{item.round}</p>

              <div className="grid grid-cols-2 gap-2 text-xs text-[#9CA3AF]">
                <span className="flex items-center gap-1.5">
                  <Calendar className="h-3.5 w-3.5" /> {item.date}
                </span>
                <span className="flex items-center gap-1.5">
                  <Clock className="h-3.5 w-3.5" /> {item.time} ({item.durationMinutes}m)
                </span>
                <span className="flex items-center gap-1.5 col-span-2">
                  <UserCheck className="h-3.5 w-3.5 text-[#22C55E]" /> Interviewer: {item.interviewerName}
                </span>
              </div>

              <div className="pt-3 border-t border-[#30363D] flex items-center justify-between">
                <Badge variant={item.status === 'Completed' ? 'success' : 'default'}>
                  {item.status}
                </Badge>
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() =>
                    toast({
                      title: 'Joining Interview Room (Mock)',
                      description: `Room: ${item.meetingLink}`,
                      type: 'info',
                    })
                  }
                >
                  <Video className="h-3.5 w-3.5" />
                  Join Room
                </Button>
              </div>
            </CardContent>
          </Card>
        ))}
      </div>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Schedule New Interview"
        description="Assign an interviewer, round type, and time slot."
      >
        <form onSubmit={handleSchedule} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Candidate Name</label>
            <input
              required
              value={candidateName}
              onChange={(e) => setCandidateName(e.target.value)}
              placeholder="e.g. Aarav Mehta"
              className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Interviewer Name</label>
            <input
              required
              value={interviewerName}
              onChange={(e) => setInterviewerName(e.target.value)}
              placeholder="e.g. Sarah Jenkins"
              className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-3 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
            />
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Type</label>
              <select
                value={type}
                onChange={(e) => setType(e.target.value as InterviewType)}
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-2.5 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              >
                <option value="Technical">Technical</option>
                <option value="System Design">System Design</option>
                <option value="Managerial">Managerial</option>
                <option value="HR">HR</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Date</label>
              <input
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-2.5 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#F9FAFB] mb-1">Time</label>
              <input
                value={time}
                onChange={(e) => setTime(e.target.value)}
                className="w-full rounded-lg border border-[#30363D] bg-[#0D1117] px-2.5 py-2 text-sm text-[#F9FAFB] focus:border-[#6366F1] focus:outline-none"
              />
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Confirm Schedule</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
