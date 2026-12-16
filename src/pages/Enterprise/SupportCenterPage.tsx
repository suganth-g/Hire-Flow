import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { supportApi, type SupportTicketData } from '@/services/hireflowApi';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/components/common/Toast';
import { LifeBuoy, Plus, Send, Paperclip, Lock, Download, Search } from 'lucide-react';

export const SupportCenterPage: React.FC = () => {
  const { user } = useAuth();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const isAgent = user?.roles?.some((r) => r === 'ADMIN' || r === 'SUPPORT_AGENT') ?? false;

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [showNew, setShowNew] = useState(false);
  const [subject, setSubject] = useState('');
  const [category, setCategory] = useState('TECHNICAL');
  const [priority, setPriority] = useState('MEDIUM');
  const [description, setDescription] = useState('');

  const [selectedTicket, setSelectedTicket] = useState<SupportTicketData | null>(null);
  const [replyText, setReplyText] = useState('');
  const [internalNote, setInternalNote] = useState(false);

  const { data: tickets = [], isLoading } = useQuery({
    queryKey: ['support-tickets', statusFilter, search],
    queryFn: () => supportApi.listTickets({ status: statusFilter, search }),
  });

  const activeTicket = selectedTicket ?? tickets[0] ?? null;

  const { data: messages = [] } = useQuery({
    queryKey: ['support-messages', activeTicket?.id],
    queryFn: () => supportApi.listMessages(activeTicket!.id),
    enabled: !!activeTicket,
  });

  const createMutation = useMutation({
    mutationFn: () => supportApi.createTicket({ category, subject, description, priority }),
    onSuccess: (created) => {
      toast({ title: `Ticket ${created.ticketNumber} created`, type: 'success' });
      setShowNew(false);
      setSubject('');
      setDescription('');
      setSelectedTicket(created);
      queryClient.invalidateQueries({ queryKey: ['support-tickets'] });
    },
    onError: () => toast({ title: 'Failed to create ticket', type: 'error' }),
  });

  const replyMutation = useMutation({
    mutationFn: () => supportApi.addMessage(activeTicket!.id, { messageBody: replyText, internalNote }),
    onSuccess: () => {
      setReplyText('');
      setInternalNote(false);
      queryClient.invalidateQueries({ queryKey: ['support-messages', activeTicket?.id] });
    },
    onError: () => toast({ title: 'Failed to send reply', type: 'error' }),
  });

  const updateStatusMutation = useMutation({
    mutationFn: (status: string) => supportApi.updateTicket(activeTicket!.id, { status }),
    onSuccess: (updated) => {
      setSelectedTicket(updated);
      toast({ title: `Ticket moved to ${updated.status}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['support-tickets'] });
    },
  });

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !activeTicket) return;
    try {
      await supportApi.uploadAttachment(activeTicket.id, file);
      toast({ title: 'Attachment uploaded', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['support-messages', activeTicket.id] });
    } catch {
      toast({ title: 'Attachment rejected (allowed: pdf, png, jpg, txt, log, csv <= 5MB)', type: 'error' });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Customer Support Center</h1>
          <p className="text-sm text-slate-500 mt-1">
            Submit support tickets, share protected logs/attachments, and collaborate with HireFlow engineers
          </p>
        </div>
        <button
          onClick={() => setShowNew((v) => !v)}
          className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold flex items-center gap-2 self-start cursor-pointer"
        >
          <Plus className="w-4 h-4" /> New Ticket
        </button>
      </div>

      {showNew && (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <h2 className="text-base font-semibold text-slate-900">Create Support Ticket</h2>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <input
              type="text"
              placeholder="Ticket Subject"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              className="md:col-span-1 px-3.5 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="px-3.5 py-2 rounded-xl border border-slate-300 text-sm"
            >
              {['TECHNICAL', 'BILLING', 'ACCOUNT_ACCESS', 'INTERVIEWS', 'ASSESSMENTS', 'PRIVACY', 'OTHER'].map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
            <select
              value={priority}
              onChange={(e) => setPriority(e.target.value)}
              className="px-3.5 py-2 rounded-xl border border-slate-300 text-sm"
            >
              {['LOW', 'MEDIUM', 'HIGH', 'URGENT'].map((p) => (
                <option key={p} value={p}>{p}</option>
              ))}
            </select>
          </div>
          <textarea
            rows={3}
            placeholder="Describe the issue, affected workspace, and steps to reproduce..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="w-full p-3 rounded-xl border border-slate-300 text-sm"
          />
          <div className="flex justify-end gap-2">
            <button onClick={() => setShowNew(false)} className="px-4 py-2 rounded-xl bg-slate-100 text-slate-700 text-sm cursor-pointer">
              Cancel
            </button>
            <button
              onClick={() => createMutation.mutate()}
              disabled={!subject.trim() || !description.trim() || createMutation.isPending}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-semibold cursor-pointer"
            >
              Submit Ticket
            </button>
          </div>
        </div>
      )}

      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search ticket number or subject..."
            className="w-full pl-10 pr-3 py-2 rounded-xl border border-slate-300 bg-white text-sm"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="px-3 py-2 rounded-xl border border-slate-300 bg-white text-sm"
        >
          <option value="ALL">All Statuses</option>
          {['OPEN', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'ESCALATED', 'RESOLVED', 'CLOSED'].map((st) => (
            <option key={st} value={st}>{st}</option>
          ))}
        </select>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 space-y-2.5">
          {isLoading ? (
            <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
          ) : tickets.length === 0 ? (
            <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center text-slate-500 text-sm">
              No support tickets found. Create one when you need assistance.
            </div>
          ) : (
            tickets.map((t) => (
              <button
                key={t.id}
                onClick={() => setSelectedTicket(t)}
                className={`w-full text-left p-4 rounded-2xl border transition-colors cursor-pointer ${
                  activeTicket?.id === t.id
                    ? 'bg-blue-50/70 border-blue-500'
                    : 'bg-white border-slate-200 hover:border-slate-300'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-bold text-blue-600">{t.ticketNumber}</span>
                  <span className="text-[11px] px-2 py-0.5 rounded-full bg-slate-100 text-slate-700 font-medium">
                    {t.status}
                  </span>
                </div>
                <p className="text-sm font-semibold text-slate-900 mt-1">{t.subject}</p>
                <p className="text-xs text-slate-500 mt-1">
                  {t.category} • Priority: {t.priority} • {new Date(t.createdAt).toLocaleDateString()}
                </p>
              </button>
            ))
          )}
        </div>

        <div className="lg:col-span-7">
          {activeTicket ? (
            <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
              <div className="flex flex-wrap items-start justify-between gap-3 pb-4 border-b border-slate-100">
                <div>
                  <div className="flex items-center gap-2">
                    <LifeBuoy className="w-4 h-4 text-blue-600" />
                    <span className="text-xs font-bold text-blue-600">{activeTicket.ticketNumber}</span>
                    <span className="text-xs px-2 py-0.5 rounded-full bg-slate-100 text-slate-700">{activeTicket.priority}</span>
                  </div>
                  <h2 className="text-lg font-bold text-slate-900 mt-1">{activeTicket.subject}</h2>
                  <p className="text-xs text-slate-600 mt-1">{activeTicket.description}</p>
                </div>

                {isAgent ? (
                  <select
                    value={activeTicket.status}
                    onChange={(e) => updateStatusMutation.mutate(e.target.value)}
                    className="px-3 py-1.5 rounded-xl border border-slate-300 text-xs font-medium"
                  >
                    {['OPEN', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'ESCALATED', 'RESOLVED', 'CLOSED'].map((st) => (
                      <option key={st} value={st}>{st}</option>
                    ))}
                  </select>
                ) : activeTicket.status !== 'CLOSED' ? (
                  <button
                    onClick={() => updateStatusMutation.mutate('CLOSED')}
                    className="px-3 py-1.5 rounded-xl border border-slate-200 hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer"
                  >
                    Close Ticket
                  </button>
                ) : null}
              </div>

              <div className="space-y-2.5 max-h-72 overflow-y-auto">
                {messages.map((m) => (
                  <div
                    key={m.id}
                    className={`p-3 rounded-xl border text-xs ${
                      m.internalNote
                        ? 'bg-amber-50 border-amber-200'
                        : 'bg-slate-50 border-slate-200'
                    }`}
                  >
                    <div className="flex items-center justify-between text-slate-500 mb-1">
                      <span className="font-semibold text-slate-900 flex items-center gap-1">
                        {m.internalNote && <Lock className="w-3 h-3 text-amber-600" />}
                        {m.senderEmail} {m.internalNote ? '(Internal Note)' : ''}
                      </span>
                      <span>{new Date(m.createdAt).toLocaleString()}</span>
                    </div>
                    <p className="text-slate-700 whitespace-pre-wrap">{m.messageBody}</p>
                    {m.attachmentUrl && m.attachmentName && (
                      <button
                        onClick={() => supportApi.downloadAttachment(m.attachmentUrl!, m.attachmentName!)}
                        className="mt-2 inline-flex items-center gap-1 text-blue-600 hover:underline font-medium cursor-pointer"
                      >
                        <Download className="w-3.5 h-3.5" /> {m.attachmentName}
                      </button>
                    )}
                  </div>
                ))}
              </div>

              <div className="space-y-2.5 pt-2 border-t border-slate-100">
                <textarea
                  rows={2}
                  value={replyText}
                  onChange={(e) => setReplyText(e.target.value)}
                  placeholder="Write a reply..."
                  className="w-full p-2.5 rounded-xl border border-slate-300 text-xs"
                />
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-3">
                    <label className="inline-flex items-center gap-1.5 text-xs text-slate-600 hover:text-slate-900 cursor-pointer">
                      <Paperclip className="w-3.5 h-3.5" /> Attach File
                      <input type="file" className="hidden" onChange={handleFileUpload} />
                    </label>
                    {isAgent && (
                      <label className="inline-flex items-center gap-1.5 text-xs text-amber-700 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={internalNote}
                          onChange={(e) => setInternalNote(e.target.checked)}
                        />
                        Internal Agent Note
                      </label>
                    )}
                  </div>
                  <button
                    onClick={() => replyMutation.mutate()}
                    disabled={!replyText.trim() || replyMutation.isPending}
                    className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                  >
                    <Send className="w-3.5 h-3.5" /> Post Reply
                  </button>
                </div>
              </div>
            </div>
          ) : (
            <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center text-sm text-slate-500">
              Select a support ticket on the left to view conversation and attachments.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
