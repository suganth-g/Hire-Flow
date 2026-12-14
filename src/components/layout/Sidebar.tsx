import React from 'react';
import { NavLink } from 'react-router-dom';
import {
  LayoutDashboard,
  Briefcase,
  Users,
  FileText,
  GitBranch,
  Code2,
  BookOpen,
  CheckCircle2,
  Trophy,
  Calendar,
  Video,
  ClipboardCheck,
  Sparkles,
  Bot,
  Target,
  BarChart3,
  FileBarChart,
  Bell,
  Settings,
  ChevronLeft,
  ChevronRight,
  X,
} from 'lucide-react';
import { BrandLogo } from '@/components/common/BrandLogo';
import { cn } from '@/utils/cn';

interface NavItem {
  label: string;
  to: string;
  icon: React.ComponentType<{ className?: string }>;
}

interface NavGroup {
  title: string;
  items: NavItem[];
}

const navGroups: NavGroup[] = [
  {
    title: 'OVERVIEW',
    items: [
      { label: 'Dashboard', to: '/', icon: LayoutDashboard },
      { label: 'Analytics', to: '/analytics', icon: BarChart3 },
      { label: 'Reports', to: '/reports', icon: FileBarChart },
    ],
  },
  {
    title: 'RECRUITMENT',
    items: [
      { label: 'Jobs', to: '/jobs', icon: Briefcase },
      { label: 'Candidates', to: '/candidates', icon: Users },
      { label: 'Applications', to: '/applications', icon: FileText },
      { label: 'ATS Pipeline', to: '/pipeline', icon: GitBranch },
    ],
  },
  {
    title: 'ASSESSMENTS',
    items: [
      { label: 'Coding Workspace', to: '/assessments', icon: Code2 },
      { label: 'Question Bank', to: '/question-bank', icon: BookOpen },
      { label: 'Passed Programs', to: '/passed-programs', icon: CheckCircle2 },
      { label: 'Leaderboard', to: '/leaderboard', icon: Trophy },
    ],
  },
  {
    title: 'INTERVIEWS',
    items: [
      { label: 'Interview Schedule', to: '/interviews', icon: Calendar },
      { label: 'Live Interviews', to: '/live-interviews', icon: Video },
      { label: 'Interview Feedback', to: '/feedback', icon: ClipboardCheck },
    ],
  },
  {
    title: 'INTELLIGENCE',
    items: [
      { label: 'AI Question Studio', to: '/ai/interview-assistant', icon: Bot },
      { label: 'AI Resume Analyzer', to: '/ai/resume-analyzer', icon: Sparkles },
      { label: 'Skill Gap Analysis', to: '/ai/skill-gap', icon: Target },
    ],
  },
  {
    title: 'SYSTEM',
    items: [
      { label: 'Notifications', to: '/notifications', icon: Bell },
      { label: 'Settings', to: '/settings', icon: Settings },
    ],
  },
];

interface SidebarProps {
  collapsed: boolean;
  onToggleCollapse: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
}) => {
  return (
    <>
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 bg-slate-900/30 backdrop-blur-xs lg:hidden"
          onClick={onCloseMobile}
          aria-hidden="true"
        />
      )}

      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-50 flex flex-col border-r border-slate-200 bg-white transition-all duration-200 lg:static',
          collapsed ? 'w-[72px]' : 'w-64',
          mobileOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        )}
      >
        {/* Brand Header */}
        <div className="flex h-16 items-center justify-between px-4 border-b border-slate-200">
          <BrandLogo collapsed={collapsed} />
          <button
            onClick={onToggleCollapse}
            className="hidden lg:flex h-7 w-7 items-center justify-center rounded-lg text-slate-400 hover:bg-slate-100 hover:text-slate-700 transition-colors cursor-pointer"
            title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
          </button>
          <button
            onClick={onCloseMobile}
            className="lg:hidden rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700 cursor-pointer"
            aria-label="Close sidebar"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Navigation Groups */}
        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-5" aria-label="Primary Navigation">
          {navGroups.map((group) => (
            <div key={group.title}>
              {!collapsed && (
                <div className="px-3 mb-1.5 text-[11px] font-semibold tracking-wider text-slate-400 uppercase">
                  {group.title}
                </div>
              )}
              <div className="space-y-0.5">
                {group.items.map((item) => {
                  const Icon = item.icon;
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      end={item.to === '/'}
                      onClick={onCloseMobile}
                      title={collapsed ? item.label : undefined}
                      className={({ isActive }) =>
                        cn(
                          'group flex items-center gap-3 rounded-xl px-3 py-2 text-sm font-medium transition-colors',
                          collapsed && 'justify-center px-2',
                          isActive
                            ? 'bg-blue-50 text-blue-600 font-semibold'
                            : 'text-slate-600 hover:bg-slate-50 hover:text-slate-900'
                        )
                      }
                    >
                      {({ isActive }) => (
                        <>
                          <Icon
                            className={cn(
                              'h-4 w-4 shrink-0 transition-colors',
                              isActive ? 'text-blue-600' : 'text-slate-400 group-hover:text-slate-700'
                            )}
                          />
                          {!collapsed && <span className="truncate">{item.label}</span>}
                        </>
                      )}
                    </NavLink>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>

        {/* Footer */}
        {!collapsed && (
          <div className="border-t border-slate-200 p-3">
            <div className="rounded-xl bg-slate-50 border border-slate-200 p-3">
              <p className="text-xs font-semibold text-slate-900">HireFlow Enterprise</p>
              <p className="text-[11px] text-slate-500 mt-0.5">Smart Hiring OS • v2.0</p>
            </div>
          </div>
        )}
      </aside>
    </>
  );
};
