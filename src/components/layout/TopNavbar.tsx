import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Search,
  Bell,
  HelpCircle,
  Moon,
  Menu,
  ChevronDown,
  User,
  Settings,
  LogOut,
} from 'lucide-react';
import { Avatar } from '@/components/common/Avatar';
import { useToast } from '@/components/common/Toast';
import { mockNotifications } from '@/data/mockInterviews';

interface TopNavbarProps {
  onOpenMobileMenu: () => void;
}

export const TopNavbar: React.FC<TopNavbarProps> = ({ onOpenMobileMenu }) => {
  const [searchQuery, setSearchQuery] = useState('');
  const [notifOpen, setNotifOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const navigate = useNavigate();
  const { toast } = useToast();

  const unreadCount = mockNotifications.filter((n) => !n.read).length;

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    toast({
      title: `Searching for "${searchQuery}"`,
      description: 'Navigating to candidates directory.',
      type: 'info',
    });
    navigate(`/candidates?q=${encodeURIComponent(searchQuery.trim())}`);
    setSearchQuery('');
  };

  return (
    <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-4 border-b border-[#30363D] bg-[#0D1117]/95 backdrop-blur-sm px-4 lg:px-6">
      <div className="flex items-center gap-3 flex-1 max-w-xl">
        <button
          onClick={onOpenMobileMenu}
          className="lg:hidden rounded-lg p-2 text-[#9CA3AF] hover:bg-[#1F2937] hover:text-[#F9FAFB] cursor-pointer"
          aria-label="Open menu"
        >
          <Menu className="h-5 w-5" />
        </button>

        <form onSubmit={handleSearch} className="relative flex-1 max-w-md">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#9CA3AF]" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search candidates, jobs, or assessments..."
            className="w-full rounded-lg border border-[#30363D] bg-[#161B22] pl-9 pr-4 py-1.5 text-sm text-[#F9FAFB] placeholder-[#9CA3AF] focus:border-[#6366F1] focus:outline-none transition-colors"
          />
        </form>
      </div>

      <div className="flex items-center gap-2">
        {/* Theme indicator */}
        <button
          onClick={() =>
            toast({
              title: 'Professional White Mode Active',
              description: 'Clean light SaaS theme is enabled.',
              type: 'info',
            })
          }
          className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#30363D] bg-[#161B22] text-[#9CA3AF] hover:text-[#F9FAFB] hover:bg-[#1F2937] transition-colors cursor-pointer"
          title="Theme settings"
        >
          <Moon className="h-4 w-4" />
        </button>

        {/* Help */}
        <button
          onClick={() =>
            toast({
              title: 'HireFlow Documentation',
              description: 'Smart Hiring. Better Talent. Faster Decisions.',
              type: 'info',
            })
          }
          className="hidden sm:flex h-9 w-9 items-center justify-center rounded-lg border border-[#30363D] bg-[#161B22] text-[#9CA3AF] hover:text-[#F9FAFB] hover:bg-[#1F2937] transition-colors cursor-pointer"
          title="Help & Support"
        >
          <HelpCircle className="h-4 w-4" />
        </button>

        {/* Notifications */}
        <div className="relative">
          <button
            onClick={() => {
              setNotifOpen((o) => !o);
              setProfileOpen(false);
            }}
            className="relative flex h-9 w-9 items-center justify-center rounded-lg border border-[#30363D] bg-[#161B22] text-[#9CA3AF] hover:text-[#F9FAFB] hover:bg-[#1F2937] transition-colors cursor-pointer"
            title="Notifications"
          >
            <Bell className="h-4 w-4" />
            {unreadCount > 0 && (
              <span className="absolute top-1.5 right-1.5 h-2 w-2 rounded-full bg-[#6366F1]" />
            )}
          </button>

          {notifOpen && (
            <div className="absolute right-0 mt-2 w-80 rounded-xl border border-[#30363D] bg-[#161B22] shadow-2xl p-3 z-50">
              <div className="flex items-center justify-between pb-2 mb-2 border-b border-[#30363D]">
                <span className="text-xs font-semibold text-[#F9FAFB]">Notifications</span>
                <button
                  onClick={() => {
                    setNotifOpen(false);
                    navigate('/notifications');
                  }}
                  className="text-xs text-[#6366F1] hover:underline cursor-pointer"
                >
                  View all
                </button>
              </div>
              <div className="space-y-2">
                {mockNotifications.map((n) => (
                  <div
                    key={n.id}
                    className="rounded-lg bg-[#0D1117] p-2.5 border border-[#30363D]/60"
                  >
                    <p className="text-xs font-medium text-[#F9FAFB]">{n.title}</p>
                    <p className="text-[11px] text-[#9CA3AF] mt-0.5">{n.description}</p>
                    <p className="text-[10px] text-[#9CA3AF]/70 mt-1">{n.time}</p>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        {/* User Profile Dropdown */}
        <div className="relative">
          <button
            onClick={() => {
              setProfileOpen((o) => !o);
              setNotifOpen(false);
            }}
            className="flex items-center gap-2.5 rounded-lg border border-[#30363D] bg-[#161B22] pl-1.5 pr-2.5 py-1 hover:bg-[#1F2937] transition-colors cursor-pointer"
          >
            <Avatar name="Alex Morgan" size="sm" />
            <div className="hidden md:block text-left leading-tight">
              <p className="text-xs font-medium text-[#F9FAFB]">Alex Morgan</p>
              <p className="text-[10px] text-[#9CA3AF]">Lead Recruiter</p>
            </div>
            <ChevronDown className="h-3.5 w-3.5 text-[#9CA3AF]" />
          </button>

          {profileOpen && (
            <div className="absolute right-0 mt-2 w-48 rounded-xl border border-[#30363D] bg-[#161B22] shadow-2xl p-1.5 z-50">
              <button
                onClick={() => {
                  setProfileOpen(false);
                  navigate('/settings');
                }}
                className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-xs text-[#F9FAFB] hover:bg-[#1F2937] cursor-pointer"
              >
                <User className="h-3.5 w-3.5 text-[#9CA3AF]" />
                Profile
              </button>
              <button
                onClick={() => {
                  setProfileOpen(false);
                  navigate('/settings');
                }}
                className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-xs text-[#F9FAFB] hover:bg-[#1F2937] cursor-pointer"
              >
                <Settings className="h-3.5 w-3.5 text-[#9CA3AF]" />
                Settings
              </button>
              <div className="my-1 border-t border-[#30363D]" />
              <button
                onClick={() => {
                  setProfileOpen(false);
                  toast({
                    title: 'Signed out (Demo)',
                    description: 'Authentication will be enabled in Phase 2.',
                    type: 'info',
                  });
                }}
                className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-xs text-[#EF4444] hover:bg-[#EF4444]/10 cursor-pointer"
              >
                <LogOut className="h-3.5 w-3.5" />
                Sign out
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
};
