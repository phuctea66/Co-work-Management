import { AlignLeft } from 'lucide-react';

export default function CardItem({ card, onClick }) {
  return (
    <button
      type="button"
      onClick={() => onClick(card)}
      className="w-full rounded-lg border border-slate-200 bg-white p-3 text-left shadow-xs transition-all hover:border-indigo-300 hover:shadow-sm"
    >
      <p className="text-sm font-medium text-slate-900 break-words">{card.title}</p>
      {card.description && (
        <div className="mt-2 flex items-center gap-1 text-xs text-slate-500">
          <AlignLeft className="h-3.5 w-3.5 shrink-0" />
          <span className="truncate">{card.description}</span>
        </div>
      )}
    </button>
  );
}
