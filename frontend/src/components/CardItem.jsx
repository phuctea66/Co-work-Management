import { AlignLeft, GripVertical } from 'lucide-react';

export default function CardItem({ card, isDragging = false, isOverlay = false }) {
  const stateClasses = isOverlay
    ? 'cursor-grabbing border-indigo-400 shadow-lg ring-2 ring-indigo-500/40 rotate-1'
    : isDragging
      ? 'border-dashed border-indigo-300 opacity-40'
      : 'cursor-pointer border-slate-200 shadow-xs hover:border-indigo-300 hover:bg-slate-50 hover:shadow-sm';

  const gripColorClass = isOverlay
    ? 'text-indigo-500'
    : 'text-slate-300 transition-colors group-hover:text-slate-500';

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
      </div>
    </div>
  );
}
