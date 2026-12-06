import React from 'react';
import clsx from 'clsx';

const palettes = [
  'bg-brand-100 text-brand-800',
  'bg-earth-100 text-earth-700',
  'bg-turmeric-100 text-turmeric-800',
  'bg-field-100 text-field-700',
  'bg-info-50 text-info-700',
  'bg-paper-sunken text-slate-700'
];

const tint = (name) => {
  let hash = 0;
  for (const char of String(name)) hash = (hash * 31 + char.codePointAt(0)) >>> 0;
  return palettes[hash % palettes.length];
};

export default function ProfileAvatar({ name = 'User', role, size = 'md', shape = 'rounded' }) {
  const initials = (name || 'User')
    .split(' ')
    .filter(Boolean)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const sizes = {
    sm: 'h-9 w-9 text-xs',
    md: 'h-11 w-11 text-sm',
    lg: 'h-14 w-14 text-base'
  };

  return (
    <span
      className={clsx(
        'inline-flex shrink-0 items-center justify-center font-semibold',
        shape === 'circle' ? 'rounded-full' : 'rounded-lg',
        tint(name),
        sizes[size]
      )}
      aria-label={`${name}${role ? `, ${role}` : ''}`}
    >
      {initials || 'AR'}
    </span>
  );
}
