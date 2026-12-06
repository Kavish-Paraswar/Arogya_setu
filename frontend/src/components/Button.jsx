import React from 'react';
import clsx from 'clsx';

const variants = {
  primary: 'border-brand-700 bg-brand-700 text-white hover:border-brand-800 hover:bg-brand-800 active:bg-brand-900',
  secondary: 'border-line bg-white text-slate-800 hover:border-line-strong hover:bg-paper active:bg-paper-sunken',
  warm: 'border-earth-400 bg-earth-400 text-slate-950 hover:border-earth-500 hover:bg-earth-500',
  subtle: 'border-brand-100 bg-brand-50 text-brand-800 hover:bg-brand-100',
  danger: 'border-danger-50 bg-danger-50 text-danger-700 hover:border-red-200 hover:bg-red-100',
  dark: 'border-slate-900 bg-slate-900 text-white hover:bg-slate-800',
  ghost: 'border-transparent bg-transparent text-slate-700 hover:bg-paper-sunken'
};

const sizes = {
  sm: 'h-9 px-3 text-sm',
  md: 'h-11 px-4 text-sm',
  lg: 'h-12 px-5 text-base'
};

function Spinner() {
  return (
    <span
      className="h-4 w-4 shrink-0 animate-spin rounded-full border-2 border-current border-r-transparent opacity-80"
      aria-hidden="true"
    />
  );
}

/**
 * Shared button. `loading` shows a spinner and sets aria-busy while keeping the label (and so the accessible name).
 * A loading button is also disabled, so a second click cannot submit twice.
 */
export default function Button({
  as: Component = 'button',
  variant = 'primary',
  size = 'md',
  className,
  children,
  icon: Icon,
  type = 'button',
  loading = false,
  disabled,
  ...props
}) {
  const isButton = Component === 'button';
  return (
    <Component
      type={isButton ? type : undefined}
      disabled={isButton ? disabled || loading : disabled}
      aria-busy={loading || undefined}
      className={clsx(
        'inline-flex select-none items-center justify-center gap-2 whitespace-nowrap rounded-md border font-semibold',
        'transition duration-150 ease-out active:scale-[0.98]',
        'disabled:cursor-not-allowed disabled:opacity-55 disabled:active:scale-100',
        variants[variant] || variants.primary,
        sizes[size] || sizes.md,
        className
      )}
      {...props}
    >
      {loading ? <Spinner /> : Icon && <Icon size={17} strokeWidth={1.9} aria-hidden="true" />}
      {children}
    </Component>
  );
}
