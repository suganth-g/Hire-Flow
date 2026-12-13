import React from 'react';
import { cn } from '@/utils/cn';

interface AvatarProps {
  name: string;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

export const Avatar: React.FC<AvatarProps> = ({ name, size = 'md', className }) => {
  const initials = name
    .split(' ')
    .map((n) => n[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  const sizes = {
    sm: 'h-7 w-7 text-[11px]',
    md: 'h-9 w-9 text-xs',
    lg: 'h-12 w-12 text-sm',
  };

  return (
    <div
      className={cn(
        'flex shrink-0 items-center justify-center rounded-full bg-[#6366F1]/20 border border-[#6366F1]/40 font-semibold text-[#A5B4FC]',
        sizes[size],
        className
      )}
    >
      {initials}
    </div>
  );
};
