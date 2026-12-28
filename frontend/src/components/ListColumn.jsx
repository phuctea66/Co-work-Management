import { useState } from 'react';
import { useDroppable } from '@dnd-kit/core';
import { SortableContext, verticalListSortingStrategy } from '@dnd-kit/sortable';
import { Pencil, Plus, Trash2, X } from 'lucide-react';
import { toCardDndId, toListDndId } from '../utils/kanbanDnd';
import SortableCard from './SortableCard';

export default function ListColumn({
  list,
  membersById = {},
  onRenameList,
  onDeleteList,
  onCreateCard,
  onSelectCard,
  isDragDisabled = false,
}) {
  const [isEditingTitle, setIsEditingTitle] = useState(false);
  const [editTitle, setEditTitle] = useState(list.title);
  const [renameError, setRenameError] = useState('');
  const [isRenaming, setIsRenaming] = useState(false);

  const [newCardTitle, setNewCardTitle] = useState('');
  const [cardError, setCardError] = useState('');
  const [isAddingCard, setIsAddingCard] = useState(false);

  const { setNodeRef, isOver } = useDroppable({
    id: toListDndId(list.id),
    data: {
      type: 'list',
      listId: list.id,
    },
    disabled: isDragDisabled,
  });

  const sortableItems = list.cards.map((card) => toCardDndId(card.id));

  function startEditingTitle() {
    setEditTitle(list.title);
    setRenameError('');
    setIsEditingTitle(true);
  }

  function cancelEditingTitle() {
    setEditTitle(list.title);
    setRenameError('');
    setIsEditingTitle(false);
  }

  async function handleRenameSubmit(event) {
    event.preventDefault();
    setRenameError('');
    setIsRenaming(true);

    try {
      await onRenameList(list.id, { title: editTitle });
      setIsEditingTitle(false);
    } catch (err) {
      setRenameError(err.fieldErrors?.title || err.message || 'Không thể đổi tên cột');
    } finally {
      setIsRenaming(false);
    }
  }

  async function handleAddCardSubmit(event) {
    event.preventDefault();
    setCardError('');
    setIsAddingCard(true);

    try {
      await onCreateCard(list.id, { title: newCardTitle, description: null });
      setNewCardTitle('');
    } catch (err) {
      setCardError(err.fieldErrors?.title || err.message || 'Không thể tạo thẻ mới');
    } finally {
      setIsAddingCard(false);
    }
  }

  return (
    <div
      data-list-id={list.id}
      className="flex w-76 shrink-0 flex-col rounded-xl border border-slate-200 bg-slate-100/80 p-3"
    >
      <div className="mb-3">
        {isEditingTitle ? (
          <form onSubmit={handleRenameSubmit} className="space-y-1.5">
            <div className="flex items-center gap-1.5">
              <input
                type="text"
                value={editTitle}
                onChange={(event) => setEditTitle(event.target.value)}
                disabled={isRenaming}
                autoFocus
                maxLength={150}
                onKeyDown={(event) => {
                  if (event.key === 'Escape' && !isRenaming) {
                    cancelEditingTitle();
                  }
                }}
                className="w-full rounded-lg border border-indigo-400 bg-white px-2.5 py-1 text-sm font-semibold text-slate-900 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
              />
              <button
                type="submit"
                disabled={isRenaming}
                className="shrink-0 rounded-lg bg-indigo-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                Lưu
              </button>
              <button
                type="button"
                disabled={isRenaming}
                onClick={cancelEditingTitle}
                aria-label="Hủy đổi tên cột"
                className="shrink-0 rounded-lg p-1 text-slate-500 hover:bg-slate-200 hover:text-slate-700 disabled:opacity-50"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            {renameError && <p className="text-xs text-red-600">{renameError}</p>}
          </form>
        ) : (
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2">
              <button
                type="button"
                onClick={startEditingTitle}
                className="truncate text-left text-sm font-semibold text-slate-900 hover:text-indigo-600"
                title="Bấm để đổi tên cột"
              >
                {list.title}
              </button>
              <span className="inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-slate-200 px-1.5 text-xs font-medium text-slate-700">
                {list.cards.length}
              </span>
            </div>

            <div className="flex shrink-0 items-center gap-1">
              <button
                type="button"
                onClick={startEditingTitle}
                aria-label={`Đổi tên cột ${list.title}`}
                className="rounded-lg p-1.5 text-slate-500 transition-colors hover:bg-slate-200 hover:text-slate-800"
              >
                <Pencil className="h-3.5 w-3.5" />
              </button>
              <button
                type="button"
                onClick={() => onDeleteList(list)}
                aria-label={`Xóa cột ${list.title}`}
                className="rounded-lg p-1.5 text-slate-500 transition-colors hover:bg-red-50 hover:text-red-600"
              >
                <Trash2 className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>

      <SortableContext items={sortableItems} strategy={verticalListSortingStrategy}>
        <div
          ref={setNodeRef}
          data-droppable-list-id={list.id}
          className={`flex min-h-24 flex-1 flex-col gap-2 rounded-lg p-1 transition-colors ${
            isOver ? 'bg-indigo-50/70 ring-2 ring-indigo-300/60' : ''
          }`}
        >
          {list.cards.length === 0 ? (
            <div className="flex flex-1 items-center justify-center rounded-lg border border-dashed border-slate-300 px-3 py-4 text-center text-xs text-slate-400">
              Chưa có thẻ nào
            </div>
          ) : (
            list.cards.map((card) => (
              <SortableCard
                key={card.id}
                card={card}
                assignee={card.assigneeId ? membersById[card.assigneeId] || null : null}
                onSelectCard={onSelectCard}
                disabled={isDragDisabled}
              />
            ))
          )}
        </div>
      </SortableContext>

      <form onSubmit={handleAddCardSubmit} className="mt-3 space-y-1.5 border-t border-slate-200 pt-3">
        <div className="flex items-center gap-1.5">
          <input
            type="text"
            value={newCardTitle}
            onChange={(event) => setNewCardTitle(event.target.value)}
            disabled={isAddingCard}
            maxLength={200}
            placeholder="Thêm thẻ mới..."
            className="w-full rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
          />
          <button
            type="submit"
            disabled={isAddingCard}
            aria-label={`Thêm thẻ vào ${list.title}`}
            className="inline-flex shrink-0 items-center justify-center rounded-lg bg-indigo-600 p-2 text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            <Plus className="h-4 w-4" />
          </button>
        </div>
        {cardError && <p className="text-xs text-red-600">{cardError}</p>}
      </form>
    </div>
  );
}
