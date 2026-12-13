import React from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { notificationsApi } from '@/services/hireflowApi';
import { Bell, Check } from 'lucide-react';

export const NotificationsPage: React.FC = () => {
  const queryClient = useQueryClient();
  const { data: notifications = [], isLoading } = useQuery({
    queryKey: ['notifications'],
    queryFn: notificationsApi.list,
  });

  const markReadMutation = useMutation({
    mutationFn: (id: number) => notificationsApi.markRead(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold text-zinc-100">Notifications</h1>
        <p className="text-sm text-zinc-400 mt-1">
          Stay updated on assessment evaluations, interview schedules, and account activity
        </p>
      </div>

      {isLoading ? (
        <div className="h-32 rounded-xl bg-zinc-900/60 border border-zinc-800 animate-pulse" />
      ) : notifications.length === 0 ? (
        <div className="p-8 rounded-xl bg-zinc-900/70 border border-zinc-800 text-center text-zinc-400 text-sm">
          No notifications yet.
        </div>
      ) : (
        <div className="space-y-3">
          {notifications.map((n) => (
            <div
              key={n.id}
              className={`p-4 rounded-xl border flex items-start justify-between gap-4 ${
                n.read
                  ? 'bg-zinc-900/40 border-zinc-800/60'
                  : 'bg-zinc-900/90 border-indigo-500/30'
              }`}
            >
              <div className="flex items-start gap-3">
                <Bell className={`w-5 h-5 mt-0.5 ${n.read ? 'text-zinc-500' : 'text-indigo-400'}`} />
                <div>
                  <h3 className="text-sm font-semibold text-zinc-100">{n.title}</h3>
                  <p className="text-xs text-zinc-400 mt-1">{n.message}</p>
                  <span className="text-[11px] text-zinc-500 mt-2 block">
                    {new Date(n.createdAt).toLocaleString()}
                  </span>
                </div>
              </div>
              {!n.read && (
                <button
                  onClick={() => markReadMutation.mutate(n.id)}
                  className="px-3 py-1.5 rounded-lg bg-zinc-800 hover:bg-zinc-700 text-xs text-zinc-200 flex items-center gap-1 shrink-0"
                >
                  <Check className="w-3.5 h-3.5" /> Mark Read
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
