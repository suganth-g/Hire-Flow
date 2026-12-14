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
        <h1 className="text-2xl font-bold text-slate-900">Notifications</h1>
        <p className="text-sm text-slate-500 mt-1">
          Stay updated on assessment evaluations, interview schedules, and account activity
        </p>
      </div>

      {isLoading ? (
        <div className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
      ) : notifications.length === 0 ? (
        <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center text-slate-500 text-sm">
          No notifications yet.
        </div>
      ) : (
        <div className="space-y-3">
          {notifications.map((n) => (
            <div
              key={n.id}
              className={`p-4 rounded-2xl border flex items-start justify-between gap-4 shadow-xs ${
                n.read
                  ? 'bg-white border-slate-200'
                  : 'bg-blue-50/40 border-blue-200'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`p-2 rounded-xl ${n.read ? 'bg-slate-100' : 'bg-blue-100'}`}>
                  <Bell className={`w-4 h-4 ${n.read ? 'text-slate-500' : 'text-blue-600'}`} />
                </div>
                <div>
                  <h3 className="text-sm font-semibold text-slate-900">{n.title}</h3>
                  <p className="text-xs text-slate-600 mt-1">{n.message}</p>
                  <span className="text-[11px] text-slate-400 mt-2 block">
                    {new Date(n.createdAt).toLocaleString()}
                  </span>
                </div>
              </div>
              {!n.read && (
                <button
                  onClick={() => markReadMutation.mutate(n.id)}
                  className="px-3 py-1.5 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-xs font-medium text-slate-700 flex items-center gap-1 shrink-0 cursor-pointer"
                >
                  <Check className="w-3.5 h-3.5 text-blue-600" /> Mark Read
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
