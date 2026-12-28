import { AlignLeft, Calendar, GripVertical } from 'lucide-react';
import { getDueDateMeta, getInitials } from '../utils/cardMeta';

const DUE_BADGE_STYLES = {
  overdue: 'border-red-200 bg-red-50 text-red-700',
  soon: 'border-amber-200 bg-amber-50 text-amber-700',
  normal: 'border-slate-200 bg-slate-100 text-slate-600',
};

export default function CardItem({
  card,
  assignee = null,
  isDragging = false,
  isOverlay = false,
}) {
  const stateClasses = isOverlay
    ? 'cursor-grabbing border-indigo-400 shadow-lg ring-2 ring-indigo-500/40 rotate-1'
    : isDragging
      ? 'border-dashed border-indigo-300 opacity-40'
      : 'cursor-pointer border-slate-200 shadow-xs hover:border-indigo-300 hover:bg-slate-50 hover:shadow-sm';

  const gripColorClass = isOverlay
    ? 'text-indigo-500'
    : 'text-slate-300 transition-colors group-hover:text-slate-500';

  const dueMeta = getDueDateMeta(card.dueDate);
  const hasMeta = Boolean(dueMeta || assignee);

  return (
    <div
      className={`group flex w-full items-start gap-2 rounded-lg border bg-white p-3 text-left transition-all ${stateClasses}`}
    >
      <GripVertical
        aria-hidden="true"
        className={`mt-0.5 h-4 w-4 shrink-0 ${gripColorClass}`}
      />
      <div className="min-w-0 flex-1">
        <p className="text-sm font-medium text-slate-900 break-words">{card.title}</p>
        {card.description && (
          <div className="mt-2 flex items-center gap-1 text-xs text-slate-500">
            <AlignLeft className="h-3.5 w-3.5 shrink-0" />
            <span className="truncate">{card.description}</span>
          </div>
        )}
        {hasMeta && (
          <div className="mt-2.5 flex flex-wrap items-center gap-1.5">
            {dueMeta && (
              <span
                data-due-status={dueMeta.status}
                className={`inline-flex items-center gap-1 rounded-md border px-1.5 py-0.5 text-[11px] font-medium ${DUE_BADGE_STYLES[dueMeta.status]}`}
              >
                <Calendar aria-hidden="true" className="h-3 w-3 shrink-0" />
                <span>{dueMeta.label}</span>
              </span>
            )}
            {assignee && (
              <span
                title={assignee.fullName}
                className="inline-flex items-center gap-1 rounded-full bg-slate-100 py-0.5 pr-2 pl-0.5 text-[11px] font-medium text-slate-700"
              >
                <span className="inline-flex h-4 w-4 shrink-0 items-center justify-center rounded-full bg-indigo-100 text-[10px] font-semibold text-indigo-700">
                  {getInitials(assignee.fullName)}
                </span>
                <span className="max-w-28 truncate">{assignee.fullName}</span>
              </span>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
