import React from 'react';
import { cn } from '@/utils/cn';

interface BrandLogoProps {
  collapsed?: boolean;
  className?: string;
}

export const BrandLogo: React.FC<BrandLogoProps> = ({ collapsed = false, className }) => {
  return (
    <div className={cn('flex items-center gap-2.5 select-none', className)}>
      <div className="relative flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-[#6366F1]/15 border border-[#6366F1]/40">
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          aria-hidden="true"
        >
          <path
            d="M5 5V19M19 5V19M5 12H12.5M12.5 12L15.5 9M12.5 12L15.5 15"
            stroke="#6366F1"
            strokeWidth="2.2"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <circle cx="19" cy="5" r="2" fill="#8B5CF6" />
          <circle cx="5" cy="19" r="2" fill="#22C55E" />
        </svg>
      </div>
      {!collapsed && (
        <div className="flex flex-col leading-none">
          <span className="text-base font-bold tracking-tight text-[#F9FAFB]">
            Hire<span className="text-[#6366F1]">Flow</span>
          </span>
          <span className="text-[10px] font-medium tracking-wider text-[#9CA3AF] uppercase mt-0.5">
            Talent OS
          </span>
        </div>
      )}
    </div>
  );
};
