import React from 'react';
import clsx from 'clsx';

const tones = {
  default: 'border border-line bg-white',
  sunken: 'bg-paper-sunken',
  highlight: 'border border-brand-100 bg-brand-50/60',
  dark: 'bg-brand-900 text-white'
};

export default function Card({ as: Component = 'div', className, tone = 'default', children, ...props }) {
  return (
    <Component className={clsx('rounded-lg', tones[tone] || tones.default, className)} {...props}>
      {children}
    </Component>
  );
}
