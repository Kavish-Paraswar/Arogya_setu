import LocalizedText from './LocalizedText';
import React from 'react';
import { Link } from 'react-router-dom';
import { ChevronRight } from 'lucide-react';

/**
 * Page headline block. The page's single h1 is the TopBar title, so this renders an h2 styled as the main headline.
 * `breadcrumb` is an optional list of { label, to }.
 */
export default function PageHeader({ eyebrow, title, text, action, meta, breadcrumb }) {
  return (
    <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
      <div className="min-w-0">
        {breadcrumb?.length > 0 && (
          <nav aria-label="Breadcrumb" className="mb-2">
            <ol className="flex flex-wrap items-center gap-1 text-xs font-medium text-slate-500">
              {breadcrumb.map((item, index) => (
                <li key={item.label} className="flex items-center gap-1">
                  {index > 0 && <ChevronRight size={12} aria-hidden="true" />}
                  {item.to ? (
                    <Link to={item.to} className="hover:text-brand-700"><LocalizedText text={item.label} /></Link>
                  ) : (
                    <span aria-current="page"><LocalizedText text={item.label} /></span>
                  )}
                </li>
              ))}
            </ol>
          </nav>
        )}
        {eyebrow && <p className="eyebrow"><LocalizedText text={eyebrow} /></p>}
        <h2 className="mt-1 font-display text-2xl font-semibold text-slate-950 md:text-[2rem] md:leading-tight">
          <LocalizedText text={title} />
        </h2>
        {text && <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600"><LocalizedText text={text} /></p>}
        {meta && <div className="mt-3">{meta}</div>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  );
}
