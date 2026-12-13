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
    items: [{ label: 'Dashboard', to: '/', icon: LayoutDashboard }],
  },
  {
    title: 'RECRUITMENT',
    items: [
      { label: 'Jobs', to: '/jobs', icon: Briefcase },
      { label: 'Candidates', to: '/candidates', icon: Users },
      { label: 'Applications', to: '/applications', icon: FileText },
      { label: 'Interview Pipeline', to: '/pipeline', icon: GitBranch },
    ],
  },
  {
    title: 'ASSESSMENTS',
    items: [
      { label: 'Coding Assessments', to: '/assessments', icon: Code2 },
      { label: 'Question Bank', to: '/question-bank', icon: BookOpen },
      { label: 'Passed Programs', to: '/passed-programs', icon: CheckCircle2 },
      { label: 'Coding Leaderboard', to: '/leaderboard', icon: Trophy },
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
      { label: 'AI Resume Analyzer', to: '/ai/resume-analyzer', icon: Sparkles },
      { label: 'AI Interview Assistant', to: '/ai/interview-assistant', icon: Bot },
      { label: 'Skill Gap Analysis', to: '/ai/skill-gap', icon: Target },
    ],
  },
  {
    title: 'ANALYTICS',
    items: [
      { label: 'Recruitment Analytics', to: '/analytics', icon: BarChart3 },
      { label: 'Reports', to: '/reports', icon: FileBarChart },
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
          className="fixed inset-0 z-40 bg-black/60 lg:hidden"
          onClick={onCloseMobile}
          aria-hidden="true"
        />
      )}

      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-50 flex flex-col border-r border-[#30363D] bg-[#111827] transition-all duration-200 lg:static',
          collapsed ? 'w-[72px]' : 'w-64',
          mobileOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        )}
      >
        {/* Brand Header */}
        <div className="flex h-16 items-center justify-between px-4 border-b border-[#30363D]">
          <BrandLogo collapsed={collapsed} />
          <button
            onClick={onToggleCollapse}
            className="hidden lg:flex h-7 w-7 items-center justify-center rounded-md text-[#9CA3AF] hover:bg-[#1F2937] hover:text-[#F9FAFB] transition-colors cursor-pointer"
            title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
          </button>
          <button
            onClick={onCloseMobile}
            className="lg:hidden rounded-md p-1 text-[#9CA3AF] hover:bg-[#1F2937] hover:text-[#F9FAFB] cursor-pointer"
            aria-label="Close sidebar"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Navigation Groups */}
        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
          {navGroups.map((group) => (
            <div key={group.title}>
              {!collapsed && (
                <div className="px-3 mb-1.5 text-[10px] font-semibold tracking-wider text-[#9CA3AF]/70 uppercase">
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
                          'group flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors',
                          collapsed && 'justify-center px-2',
                          isActive
                            ? 'bg-[#6366F1]/15 text-[#F9FAFB] border border-[#6366F1]/30'
                            : 'text-[#9CA3AF] hover:bg-[#1F2937]/70 hover:text-[#F9FAFB] border border-transparent'
                        )
                      }
                    >
                      {({ isActive }) => (
                        <>
                          <Icon
                            className={cn(
                              'h-4 w-4 shrink-0 transition-colors',
                              isActive ? 'text-[#6366F1]' : 'text-[#9CA3AF] group-hover:text-[#F9FAFB]'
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
          <div className="border-t border-[#30363D] p-3">
            <div className="rounded-lg bg-[#161B22] border border-[#30363D] p-2.5">
              <p className="text-xs font-medium text-[#F9FAFB]">Enterprise Workspace</p>
              <p className="text-[11px] text-[#9CA3AF] mt-0.5">Phase 1 UI Preview • v1.0</p>
            </div>
          </div>
        )}
      </aside>
    </>
  );
};
