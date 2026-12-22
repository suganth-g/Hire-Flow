import React from 'react';
import { cn } from '@/utils/cn';

interface BrandLogoProps {
  collapsed?: boolean;
  className?: string;
}

export const BrandLogo: React.FC<BrandLogoProps> = ({ collapsed = false, className }) => {
  return (
    <div className={cn('flex items-center gap-2.5 select-none', className)}>
      <div className="relative flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white border border-slate-200 p-0.5 shadow-xs overflow-hidden">
        <img
          src="/hireflow-logo.jpg"
          alt="HireFlow"
          className="h-full w-full object-contain"
        />
      </div>
      {!collapsed && (
        <div className="flex flex-col leading-none">
          <span className="text-base font-bold tracking-tight text-slate-900">
            Hire<span className="text-blue-600">Flow</span>
          </span>
          <span className="text-[10px] font-medium tracking-wider text-slate-500 uppercase mt-0.5">
            Talent OS
          </span>
        </div>
      )}
    </div>
  );
};
