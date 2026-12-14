import React, { useState, useEffect, useRef } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import Editor from '@monaco-editor/react';
import { interviewsApi, realtimeApi, type InterviewRecord, type ChatMessageData } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import {
  Video, VideoOff, Mic, MicOff, MonitorUp, PhoneOff, Plus, Calendar,
  Users, Send, MessageSquare, ShieldCheck, Award
} from 'lucide-react';

export const LiveInterviewsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [showCreate, setShowCreate] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [scheduledAt, setScheduledAt] = useState('');
  const [participantEmail, setParticipantEmail] = useState('');

  // Active Live Room State
  const [activeInterview, setActiveInterview] = useState<InterviewRecord | null>(null);
  const [micOn, setMicOn] = useState(true);
  const [camOn, setCamOn] = useState(true);
  const [screenSharing, setScreenSharing] = useState(false);
  const [consented, setConsented] = useState(false);
  const [sharedCode, setSharedCode] = useState('// Collaborative Interview Editor\npublic class Solution {\n    public static void main(String[] args) {\n        System.out.println("Hello HireFlow!");\n    }\n}');
  const [chatInput, setChatInput] = useState('');
  const [messages, setMessages] = useState<ChatMessageData[]>([]);
  const [scorecardScore, setScorecardScore] = useState(4);
  const [scorecardNotes, setScorecardNotes] = useState('');

  const localVideoRef = useRef<HTMLVideoElement | null>(null);
  const localStreamRef = useRef<MediaStream | null>(null);
  const wsRef = useRef<WebSocket | null>(null);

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
        participants: participantEmail ? [{ email: participantEmail, role: 'CANDIDATE' }] : [],
      }),
    onSuccess: (created) => {
      toast({ title: `Interview scheduled! Room ID: ${created.roomId}`, type: 'success' });
      setShowCreate(false);
      setTitle('');
      setDescription('');
      setParticipantEmail('');
      queryClient.invalidateQueries({ queryKey: ['interviews'] });
    },
    onError: () => toast({ title: 'Failed to schedule interview', type: 'error' }),
  });

  const joinLiveRoom = async (interview: InterviewRecord) => {
    try {
      await realtimeApi.createRoom(interview.id, 'TECHNICAL');
      await realtimeApi.joinRoom(interview.roomId);
      const history = await realtimeApi.getMessages(interview.id);
      setMessages(history);
      setActiveInterview(interview);

      // Start local camera & mic
      if (navigator.mediaDevices?.getUserMedia) {
        try {
          const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: true });
          localStreamRef.current = stream;
          if (localVideoRef.current) {
            localVideoRef.current.srcObject = stream;
          }
        } catch {
          toast({ title: 'Camera/Mic permission denied or unavailable', type: 'info' });
        }
      }

      // Connect WebSocket for real-time chat & collaborative code sync
      const wsBase = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1')
        .replace(/^http/, 'ws')
        .replace(/\/api\/v1$/, '');
      const ws = new WebSocket(`${wsBase}/ws/rooms/${interview.roomId}`);
      ws.onmessage = (event) => {
        try {
          const payload = JSON.parse(event.data);
          if (payload.type === 'CODE_SYNC') {
            setSharedCode(payload.code);
          } else if (payload.type === 'CHAT') {
            setMessages((prev) => [...prev, payload.message]);
          }
        } catch {
          // Ignore malformed WS frames
        }
      };
      wsRef.current = ws;
      toast({ title: `Joined live room ${interview.roomId}`, type: 'success' });
    } catch {
      toast({ title: 'Unable to join room', type: 'error' });
    }
  };

  const leaveLiveRoom = async () => {
    if (localStreamRef.current) {
      localStreamRef.current.getTracks().forEach((t) => t.stop());
      localStreamRef.current = null;
    }
    if (wsRef.current) {
      wsRef.current.close();
      wsRef.current = null;
    }
    if (activeInterview) {
      await realtimeApi.leaveRoom(activeInterview.roomId).catch(() => {});
    }
    setActiveInterview(null);
    setScreenSharing(false);
  };

  useEffect(() => {
    return () => {
      localStreamRef.current?.getTracks().forEach((t) => t.stop());
      wsRef.current?.close();
    };
  }, []);

  const toggleMic = () => {
    localStreamRef.current?.getAudioTracks().forEach((t) => (t.enabled = !micOn));
    setMicOn((v) => !v);
  };

  const toggleCam = () => {
    localStreamRef.current?.getVideoTracks().forEach((t) => (t.enabled = !camOn));
    setCamOn((v) => !v);
  };

  const toggleScreenShare = async () => {
    if (screenSharing) {
      setScreenSharing(false);
      return;
    }
    try {
      const screenStream = await navigator.mediaDevices.getDisplayMedia({ video: true });
      if (localVideoRef.current) {
        localVideoRef.current.srcObject = screenStream;
      }
      setScreenSharing(true);
      screenStream.getVideoTracks()[0].onended = () => setScreenSharing(false);
    } catch {
      toast({ title: 'Screen sharing cancelled or unsupported', type: 'info' });
    }
  };

  const handleCodeChange = (val: string | undefined) => {
    const next = val ?? '';
    setSharedCode(next);
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ type: 'CODE_SYNC', code: next }));
    }
  };

  const handleSendChat = async () => {
    if (!activeInterview || !chatInput.trim()) return;
    const saved = await realtimeApi.sendMessage(activeInterview.id, chatInput.trim());
    setMessages((prev) => [...prev, saved]);
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ type: 'CHAT', message: saved }));
    }
    setChatInput('');
  };

  const handleConsentToggle = async () => {
    if (!activeInterview) return;
    const next = !consented;
    await realtimeApi.setRecordingConsent(activeInterview.id, next);
    setConsented(next);
    toast({ title: next ? 'Recording consent granted' : 'Recording consent withdrawn', type: 'info' });
  };

  const handleSubmitScorecard = async () => {
    if (!activeInterview) return;
    await realtimeApi.submitScorecard(activeInterview.id, {
      overallScore: scorecardScore,
      recommendation: scorecardScore >= 4 ? 'STRONG_HIRE' : 'PROCEED',
      strengths: 'Problem solving',
      weaknesses: '',
      writtenFeedback: scorecardNotes || 'Completed technical interview.',
    });
    toast({ title: 'Evaluation scorecard submitted', type: 'success' });
    setScorecardNotes('');
  };

  if (activeInterview) {
    return (
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3 p-4 rounded-xl bg-white border border-slate-200 shadow-sm">
          <div>
            <h1 className="text-lg font-bold text-slate-900">{activeInterview.title}</h1>
            <p className="text-xs text-slate-500">Room: <code className="text-blue-600">{activeInterview.roomId}</code></p>
          </div>
          <div className="flex items-center gap-2">
            <button onClick={toggleMic} className={`p-2.5 rounded-lg border ${micOn ? 'bg-slate-100 border-slate-300 text-slate-800' : 'bg-red-50 border-red-300 text-red-600'}`}>
              {micOn ? <Mic className="w-4 h-4" /> : <MicOff className="w-4 h-4" />}
            </button>
            <button onClick={toggleCam} className={`p-2.5 rounded-lg border ${camOn ? 'bg-slate-100 border-slate-300 text-slate-800' : 'bg-red-50 border-red-300 text-red-600'}`}>
              {camOn ? <Video className="w-4 h-4" /> : <VideoOff className="w-4 h-4" />}
            </button>
            <button onClick={toggleScreenShare} className={`p-2.5 rounded-lg border ${screenSharing ? 'bg-blue-600 text-white border-blue-600' : 'bg-slate-100 border-slate-300 text-slate-800'}`}>
              <MonitorUp className="w-4 h-4" />
            </button>
            <button onClick={handleConsentToggle} className={`px-3 py-2 rounded-lg text-xs font-medium border flex items-center gap-1.5 ${consented ? 'bg-green-50 border-green-300 text-green-700' : 'bg-slate-100 border-slate-300 text-slate-700'}`}>
              <ShieldCheck className="w-4 h-4" /> {consented ? 'Consented' : 'Recording Consent'}
            </button>
            <button onClick={leaveLiveRoom} className="px-3.5 py-2 rounded-lg bg-red-600 hover:bg-red-700 text-white text-xs font-medium flex items-center gap-1.5">
              <PhoneOff className="w-4 h-4" /> Leave
            </button>
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
          {/* Left: Video & Chat */}
          <div className="lg:col-span-4 space-y-4">
            <div className="rounded-xl bg-slate-900 overflow-hidden aspect-video relative border border-slate-200">
              <video ref={localVideoRef} autoPlay muted playsInline className="w-full h-full object-cover" />
              <span className="absolute bottom-2 left-2 px-2 py-0.5 rounded bg-black/60 text-white text-xs">
                {screenSharing ? 'Screen Sharing' : 'You (Local)'}
              </span>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm flex flex-col h-72">
              <div className="flex items-center gap-2 text-sm font-semibold text-slate-900 mb-2">
                <MessageSquare className="w-4 h-4 text-blue-600" /> Live Chat
              </div>
              <div className="flex-1 overflow-y-auto space-y-2 text-xs mb-2">
                {messages.map((m, i) => (
                  <div key={i} className="p-2 rounded-lg bg-slate-50 border border-slate-200">
                    <span className="font-semibold text-slate-900">{m.senderName}: </span>
                    <span className="text-slate-700">{m.content}</span>
                  </div>
                ))}
              </div>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={chatInput}
                  onChange={(e) => setChatInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && handleSendChat()}
                  placeholder="Type a message..."
                  className="flex-1 px-3 py-1.5 rounded-lg bg-white border border-slate-300 text-xs text-slate-900"
                />
                <button onClick={handleSendChat} className="px-3 py-1.5 rounded-lg bg-blue-600 text-white">
                  <Send className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          </div>

          {/* Center & Right: Collaborative Monaco Editor + Scorecard */}
          <div className="lg:col-span-8 space-y-4">
            <div className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm">
              <h2 className="text-sm font-semibold text-slate-900 mb-2">Collaborative Code Editor (Live Sync)</h2>
              <div className="border border-slate-200 rounded-lg overflow-hidden">
                <Editor
                  height="320px"
                  language="java"
                  value={sharedCode}
                  onChange={handleCodeChange}
                  theme="vs"
                  options={{ minimap: { enabled: false }, fontSize: 14, automaticLayout: true }}
                />
              </div>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 shadow-sm space-y-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                <Award className="w-4 h-4 text-blue-600" /> Interview Evaluation Scorecard
              </div>
              <div className="flex flex-wrap gap-3 items-center">
                <label className="text-xs text-slate-600">Overall Score (1-5):</label>
                <select
                  value={scorecardScore}
                  onChange={(e) => setScorecardScore(Number(e.target.value))}
                  className="px-2.5 py-1 rounded border border-slate-300 text-xs"
                >
                  {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n}</option>)}
                </select>
                <input
                  type="text"
                  value={scorecardNotes}
                  onChange={(e) => setScorecardNotes(e.target.value)}
                  placeholder="Written feedback..."
                  className="flex-1 px-3 py-1.5 rounded-lg border border-slate-300 text-xs"
                />
                <button onClick={handleSubmitScorecard} className="px-3.5 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium">
                  Submit Scorecard
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Live Interviews &amp; Rooms</h1>
          <p className="text-sm text-slate-500 mt-1">
            Schedule interviews and join real-time WebRTC video, chat, and collaborative coding rooms
          </p>
        </div>
        <button
          onClick={() => setShowCreate((v) => !v)}
          className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-sm font-medium text-white flex items-center gap-2 self-start"
        >
          <Plus className="w-4 h-4" /> Schedule Interview
        </button>
      </div>

      {showCreate && (
        <div className="p-6 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">New Interview Room</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <input
              type="text"
              placeholder="Interview Title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="datetime-local"
              value={scheduledAt}
              onChange={(e) => setScheduledAt(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="email"
              placeholder="Candidate Email (optional)"
              value={participantEmail}
              onChange={(e) => setParticipantEmail(e.target.value)}
              className="px-3.5 py-2 rounded-lg bg-white border border-slate-300 text-sm text-slate-900"
            />
            <input
              type="text"
              placeholder="Description / Agenda"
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
              disabled={!title || !scheduledAt || createMutation.isPending}
              className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium"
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
                ? 'bg-blue-600 text-white border-blue-600'
                : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
            }`}
          >
            {st}
          </button>
        ))}
      </div>

      {isLoading ? (
        <div className="h-32 rounded-xl bg-slate-100 animate-pulse" />
      ) : interviews.length === 0 ? (
        <div className="p-8 rounded-xl bg-white border border-slate-200 text-center text-slate-500 text-sm">
          No interviews found. Schedule one above to generate a unique room ID.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {interviews.map((interview) => (
            <div key={interview.id} className="p-5 rounded-xl bg-white border border-slate-200 shadow-sm space-y-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <Video className="w-4 h-4 text-blue-600" />
                    <h3 className="font-semibold text-slate-900">{interview.title}</h3>
                  </div>
                  <p className="text-xs text-slate-500 mt-1">
                    Room ID: <code className="text-blue-600">{interview.roomId}</code>
                  </p>
                </div>
                <span className="text-xs px-2.5 py-1 rounded-full bg-slate-100 text-slate-700 font-medium">
                  {interview.status}
                </span>
              </div>
              <div className="flex items-center gap-4 text-xs text-slate-500">
                <span className="flex items-center gap-1">
                  <Calendar className="w-3.5 h-3.5" />
                  {new Date(interview.scheduledAt).toLocaleString()}
                </span>
                <span className="flex items-center gap-1">
                  <Users className="w-3.5 h-3.5" />
                  {interview.participants.length} participant(s)
                </span>
              </div>
              <div className="flex justify-end">
                <button
                  onClick={() => joinLiveRoom(interview)}
                  className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-xs font-medium flex items-center gap-1.5"
                >
                  <Video className="w-3.5 h-3.5" /> Join Live Room
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
