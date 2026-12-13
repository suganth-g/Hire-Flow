import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { dashboardApi } from '@/services/hireflowApi';
import { useAuth } from '@/context/AuthContext';
import {
  Code2,
  CheckCircle2,
  Clock,
  Award,
  Video,
  Bell,
  Activity,
} from 'lucide-react';

export const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const { data, isLoading, isError } = useQuery({
    queryKey: ['dashboard'],
    queryFn: dashboardApi.getDashboard,
  });

  const stats = [
    {
      label: 'Total Assessments',
      value: data?.totalAssessments ?? 0,
      icon: Code2,
      color: 'text-indigo-400',
      bg: 'bg-indigo-500/10 border-indigo-500/20',
    },
    {
      label: 'Completed Assessments',
      value: data?.completedAssessments ?? 0,
      icon: CheckCircle2,
      color: 'text-emerald-400',
      bg: 'bg-emerald-500/10 border-emerald-500/20',
    },
    {
      label: 'Pending Assessments',
      value: data?.pendingAssessments ?? 0,
      icon: Clock,
      color: 'text-amber-400',
      bg: 'bg-amber-500/10 border-amber-500/20',
    },
    {
      label: 'Average Score',
      value: `${data?.averageScore ?? 0}%`,
      icon: Award,
      color: 'text-purple-400',
      bg: 'bg-purple-500/10 border-purple-500/20',
    },
    {
      label: 'Upcoming Interviews',
      value: data?.upcomingInterviews ?? 0,
      icon: Video,
      color: 'text-sky-400',
      bg: 'bg-sky-500/10 border-sky-500/20',
    },
    {
      label: 'Unread Notifications',
      value: data?.unreadNotifications ?? 0,
      icon: Bell,
      color: 'text-rose-400',
      bg: 'bg-rose-500/10 border-rose-500/20',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-zinc-100">
            Welcome back, {user?.fullName || 'User'}
          </h1>
          <p className="text-sm text-zinc-400 mt-1">
            Real-time overview of your assessments, interviews, and performance
          </p>
        </div>
        <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-medium bg-indigo-500/10 text-indigo-400 border border-indigo-500/20">
          {user?.roles?.join(', ') || 'STUDENT'}
        </span>
      </div>

      {isLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {Array.from({ length: 6 }).map((_, idx) => (
            <div key={idx} className="h-28 rounded-xl bg-zinc-900/60 border border-zinc-800 animate-pulse" />
          ))}
        </div>
      ) : isError ? (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-400 text-sm">
          Unable to load dashboard metrics. Ensure the Spring Boot backend is running.
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {stats.map((stat) => {
            const Icon = stat.icon;
            return (
              <div
                key={stat.label}
                className="p-5 rounded-xl bg-zinc-900/70 border border-zinc-800 hover:border-zinc-700 transition-colors"
              >
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-xs font-medium text-zinc-400 uppercase tracking-wider">
                      {stat.label}
                    </p>
                    <p className="text-2xl font-bold text-zinc-100 mt-2">{stat.value}</p>
                  </div>
                  <div className={`p-3 rounded-xl border ${stat.bg}`}>
                    <Icon className={`w-5 h-5 ${stat.color}`} />
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <div className="rounded-xl bg-zinc-900/70 border border-zinc-800 p-6">
        <div className="flex items-center gap-2 mb-4">
          <Activity className="w-5 h-5 text-indigo-400" />
          <h2 className="text-lg font-semibold text-zinc-100">Recent Activity</h2>
        </div>
        {!data?.recentActivities?.length ? (
          <p className="text-sm text-zinc-400">
            No recent activity yet. Complete a coding assessment or schedule an interview to see updates here.
          </p>
        ) : (
          <div className="space-y-3">
            {data.recentActivities.map((act, idx) => (
              <div
                key={idx}
                className="flex items-center justify-between p-3 rounded-lg bg-zinc-950/70 border border-zinc-800/80"
              >
                <div>
                  <p className="text-sm font-medium text-zinc-200">{act.title}</p>
                  <p className="text-xs text-zinc-400 mt-0.5">{act.subtitle}</p>
                </div>
                <span className="text-xs text-zinc-500">
                  {new Date(act.timestamp).toLocaleDateString()}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
