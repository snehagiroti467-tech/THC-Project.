import React from 'react';

const STYLES = {
  CONFIRMED: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  PAID: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  VERIFIED: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  COMPLETED: 'bg-teal-50 text-teal-700 ring-teal-600/20',
  IN_PROGRESS: 'bg-sky-50 text-sky-700 ring-sky-600/20',
  SCHEDULED: 'bg-indigo-50 text-indigo-700 ring-indigo-600/20',
  PENDING_PAYMENT: 'bg-amber-50 text-amber-700 ring-amber-600/20',
  PENDING: 'bg-amber-50 text-amber-700 ring-amber-600/20',
  REFUNDED: 'bg-slate-100 text-slate-700 ring-slate-500/20',
  CANCELLED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  FAILED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  SUSPENDED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
};

export default function StatusBadge({ status }) {
  const cls = STYLES[status] || 'bg-slate-100 text-slate-700 ring-slate-500/20';
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${cls}`}>
      {String(status || '').replace(/_/g, ' ')}
    </span>
  );
}
