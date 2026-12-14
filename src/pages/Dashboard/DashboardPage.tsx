import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import { dashboardApi, analyticsPhase6Api } from '@/services/hireflowApi';
import { useAuth } from '@/context/AuthContext';
import {
  Code2,
  CheckCircle2,
  Clock,
  Award,
  Video,
  Bell,
  Activity,
  ArrowUpRight,
  Plus,
} from 'lucide-react';

export const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();

  const { data, isLoading, isError } = useQuery({
    queryKey: ['dashboard'],
    queryFn: dashboardApi.getDashboard,
  });

  const { data: funnel = [] } = useQuery({
    queryKey: ['dashboard-funnel'],
    queryFn: analyticsPhase6Api.getFunnel,
  });

  const stats = [
    {
      label: 'Total Assessments',
      value: data?.totalAssessments ?? 0,
      icon: Code2,
      iconColor: 'text-blue-600',
      iconBg: 'bg-blue-50',
      to: '/assessments',
    },
    {
      label: 'Completed Assessments',
      value: data?.completedAssessments ?? 0,
      icon: CheckCircle2,
      iconColor: 'text-emerald-600',
      iconBg: 'bg-emerald-50',
      to: '/assessments',
    },
    {
      label: 'Pending Assessments',
      value: data?.pendingAssessments ?? 0,
      icon: Clock,
      iconColor: 'text-amber-600',
      iconBg: 'bg-amber-50',
      to: '/question-bank',
    },
    {
      label: 'Average Score',
      value: `${data?.averageScore ?? 0}%`,
      icon: Award,
      iconColor: 'text-indigo-600',
      iconBg: 'bg-indigo-50',
      to: '/leaderboard',
    },
    {
      label: 'Upcoming Interviews',
      value: data?.upcomingInterviews ?? 0,
      icon: Video,
      iconColor: 'text-sky-600',
      iconBg: 'bg-sky-50',
      to: '/live-interviews',
    },
    {
      label: 'Unread Notifications',
      value: data?.unreadNotifications ?? 0,
      icon: Bell,
      iconColor: 'text-rose-600',
      iconBg: 'bg-rose-50',
      to: '/notifications',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Welcome back, {user?.fullName || 'User'}
          </h1>
          <p className="text-sm text-slate-500 mt-1">
            Real-time overview of your assessments, interviews, and hiring activity
          </p>
        </div>
        <div className="flex items-center gap-2.5">
          <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200">
            {user?.roles?.join(', ') || 'STUDENT'}
          </span>
          <button
            onClick={() => navigate('/assessments')}
            className="px-3.5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold flex items-center gap-1.5 shadow-xs cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" /> Open Workspace
          </button>
        </div>
      </div>

      {isLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {Array.from({ length: 6 }).map((_, idx) => (
            <div key={idx} className="h-32 rounded-2xl bg-white border border-slate-200 animate-pulse" />
          ))}
        </div>
      ) : isError ? (
        <div className="p-4 rounded-2xl bg-red-50 border border-red-200 text-red-700 text-sm">
          Unable to load dashboard metrics. Ensure the Spring Boot backend is running on port 8080.
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {stats.map((stat) => {
            const Icon = stat.icon;
            return (
              <button
                key={stat.label}
                onClick={() => navigate(stat.to)}
                className="text-left p-5 rounded-2xl bg-white border border-slate-200 hover:border-blue-300 hover:shadow-sm transition-all cursor-pointer group"
              >
                <div className="flex items-start justify-between">
                  <div className={`p-2.5 rounded-xl ${stat.iconBg}`}>
                    <Icon className={`w-5 h-5 ${stat.iconColor}`} />
                  </div>
                  <ArrowUpRight className="w-4 h-4 text-slate-300 group-hover:text-blue-600 transition-colors" />
                </div>
                <p className="text-2xl font-bold text-slate-900 mt-4">{stat.value}</p>
                <p className="text-xs font-medium text-slate-500 mt-1">{stat.label}</p>
              </button>
            );
          })}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Funnel / Activity Trend Chart */}
        <div className="lg:col-span-7 rounded-2xl bg-white border border-slate-200 p-6 shadow-xs">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h2 className="text-base font-semibold text-slate-900">Platform Activity Trend</h2>
              <p className="text-xs text-slate-500 mt-0.5">Live counts across platform workflow stages</p>
            </div>
            <button
              onClick={() => navigate('/analytics')}
              className="text-xs font-medium text-blue-600 hover:underline cursor-pointer"
            >
              Full Analytics
            </button>
          </div>
          <div className="h-64 w-full">
            {funnel.length === 0 ? (
              <div className="h-full flex items-center justify-center text-xs text-slate-400">
                No chart data available yet.
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={funnel} margin={{ top: 10, right: 16, left: -12, bottom: 0 }}>
                  <defs>
                    <linearGradient id="blueGrad" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#2563EB" stopOpacity={0.2} />
                      <stop offset="95%" stopColor="#2563EB" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                  <XAxis dataKey="stage" tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <YAxis tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} allowDecimals={false} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#FFFFFF',
                      borderColor: '#E2E8F0',
                      borderRadius: '12px',
                      fontSize: '12px',
                    }}
                  />
                  <Area
                    type="monotone"
                    dataKey="count"
                    stroke="#2563EB"
                    strokeWidth={2.5}
                    fillOpacity={1}
                    fill="url(#blueGrad)"
                  />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        {/* Recent Activity */}
        <div className="lg:col-span-5 rounded-2xl bg-white border border-slate-200 p-6 shadow-xs">
          <div className="flex items-center gap-2 mb-4">
            <Activity className="w-4 h-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Recent Activity</h2>
          </div>
          {!data?.recentActivities?.length ? (
            <div className="py-12 text-center">
              <p className="text-sm text-slate-500">
                No recent activity yet. Complete a coding assessment or schedule an interview to see live updates here.
              </p>
            </div>
          ) : (
            <div className="space-y-3">
              {data.recentActivities.map((act, idx) => (
                <div
                  key={idx}
                  className="flex items-center justify-between p-3 rounded-xl bg-slate-50 border border-slate-200/70"
                >
                  <div className="min-w-0 pr-3">
                    <p className="text-sm font-medium text-slate-900 truncate">{act.title}</p>
                    <p className="text-xs text-slate-500 mt-0.5 truncate">{act.subtitle}</p>
                  </div>
                  <span className="text-[11px] text-slate-400 shrink-0">
                    {new Date(act.timestamp).toLocaleDateString()}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
