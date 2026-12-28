import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Plus } from 'lucide-react';
import * as boardApi from '../api/boardApi';
import * as listApi from '../api/listApi';
import * as cardApi from '../api/cardApi';
import Navbar from '../components/Navbar';
import ListColumn from '../components/ListColumn';
import CardModal from '../components/CardModal';
import ConfirmDialog from '../components/ConfirmDialog';

export default function BoardDetailPage() {
  const { boardId } = useParams();

  const [board, setBoard] = useState(null);
  const [lists, setLists] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');

  const [newListTitle, setNewListTitle] = useState('');
  const [listError, setListError] = useState('');
  const [isCreatingList, setIsCreatingList] = useState(false);

  const [listToDelete, setListToDelete] = useState(null);
  const [isDeletingList, setIsDeletingList] = useState(false);

  const [selectedCard, setSelectedCard] = useState(null);

  useEffect(() => {
    let active = true;

    async function loadBoardData() {
      setIsLoading(true);
      setLoadError('');
      setActionError('');

      try {
        const [boardData, listsData] = await Promise.all([
          boardApi.getBoardById(boardId),
          listApi.getBoardLists(boardId),
        ]);
        if (active) {
          setBoard(boardData);
          setLists(listsData);
        }
      } catch (err) {
        if (active) {
          setLoadError(err.message || 'Không thể tải thông tin bảng');
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    loadBoardData();
    return () => {
      active = false;
    };
  }, [boardId]);

  async function handleCreateList(event) {
    event.preventDefault();
    setListError('');
    setIsCreatingList(true);

    try {
      const created = await listApi.createList(boardId, { title: newListTitle });
      setLists((prev) => [...prev, { ...created, cards: [] }]);
      setNewListTitle('');
    } catch (err) {
      setListError(err.fieldErrors?.title || err.message || 'Không thể tạo cột mới');
    } finally {
      setIsCreatingList(false);
    }
  }

  async function handleRenameList(listId, payload) {
    const updated = await listApi.updateList(listId, payload);
    setLists((prev) =>
      prev.map((item) => (item.id === listId ? { ...item, ...updated } : item))
    );
  }

  async function handleConfirmDeleteList() {
    if (!listToDelete) return;

    setIsDeletingList(true);
    setActionError('');

    try {
      await listApi.deleteList(listToDelete.id);
      setLists((prev) => prev.filter((item) => item.id !== listToDelete.id));
      if (selectedCard && selectedCard.listId === listToDelete.id) {
        setSelectedCard(null);
      }
      setListToDelete(null);
    } catch (err) {
      setActionError(err.message || 'Không thể xóa cột');
      setListToDelete(null);
    } finally {
      setIsDeletingList(false);
    }
  }

  async function handleCreateCard(listId, payload) {
    const createdCard = await cardApi.createCard(listId, payload);
    setLists((prev) =>
      prev.map((list) =>
        list.id === listId ? { ...list, cards: [...list.cards, createdCard] } : list
      )
    );
  }

  async function handleUpdateCard(cardId, payload) {
    const updatedCard = await cardApi.updateCard(cardId, payload);
    setLists((prev) =>
      prev.map((list) => ({
        ...list,
        cards: list.cards.map((card) => (card.id === cardId ? updatedCard : card)),
      }))
    );
    setSelectedCard(updatedCard);
  }

  async function handleDeleteCard(cardId) {
    await cardApi.deleteCard(cardId);
    setLists((prev) =>
      prev.map((list) => ({
        ...list,
        cards: list.cards.filter((card) => card.id !== cardId),
      }))
    );
    setSelectedCard(null);
  }

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      {isLoading ? (
        <main className="mx-auto flex w-full max-w-7xl flex-1 items-center justify-center px-4 py-12">
          <p className="text-sm text-slate-500">Đang tải bảng Kanban...</p>
        </main>
      ) : loadError ? (
        <main className="mx-auto flex w-full max-w-lg flex-1 flex-col items-center justify-center px-4 py-12 text-center">
          <div className="w-full rounded-xl border border-red-200 bg-white p-8 shadow-xs">
            <h1 className="text-lg font-semibold text-slate-900">Không thể mở bảng</h1>
            <p className="mt-2 text-sm text-red-600">{loadError}</p>
            <Link
              to="/boards"
              className="mt-6 inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Quay lại danh sách bảng</span>
            </Link>
          </div>
        </main>
      ) : (
        <>
          <div className="border-b border-slate-200 bg-white">
            <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-6">
              <div className="flex items-start gap-3">
                <Link
                  to="/boards"
                  className="mt-0.5 inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-50"
                >
                  <ArrowLeft className="h-4 w-4" />
                  <span>Quay lại</span>
                </Link>
                <div>
                  <div className="flex items-center gap-2">
                    <h1 className="text-xl font-bold text-slate-900">{board.title}</h1>
                    <span className="rounded-full bg-indigo-50 px-2 py-0.5 text-xs font-medium text-indigo-700">
                      {board.myRole}
                    </span>
                  </div>
                  {board.description && (
                    <p className="mt-1 text-sm text-slate-600">{board.description}</p>
                  )}
                </div>
              </div>
            </div>
          </div>

          <main className="mx-auto flex w-full max-w-7xl flex-1 flex-col px-4 py-6 sm:px-6">
            {actionError && (
              <div className="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-2.5 text-sm text-red-700">
                {actionError}
              </div>
            )}

            <div className="flex flex-1 items-start gap-4 overflow-x-auto pb-6">
              {lists.map((list) => (
                <ListColumn
                  key={list.id}
                  list={list}
                  onRenameList={handleRenameList}
                  onDeleteList={setListToDelete}
                  onCreateCard={handleCreateCard}
                  onSelectCard={setSelectedCard}
                />
              ))}

              <div className="w-76 shrink-0 rounded-xl border border-dashed border-slate-300 bg-white p-3">
                <form onSubmit={handleCreateList} className="space-y-2">
                  <input
                    type="text"
                    value={newListTitle}
                    onChange={(event) => setNewListTitle(event.target.value)}
                    disabled={isCreatingList}
                    maxLength={150}
                    placeholder="Tên cột mới..."
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                  />
                  {listError && <p className="text-xs text-red-600">{listError}</p>}
                  <button
                    type="submit"
                    disabled={isCreatingList}
                    className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    <Plus className="h-4 w-4" />
                    <span>{isCreatingList ? 'Đang thêm...' : 'Thêm cột mới'}</span>
                  </button>
                </form>
              </div>
            </div>
          </main>
        </>
      )}

      <CardModal
        isOpen={Boolean(selectedCard)}
        card={selectedCard}
        onClose={() => setSelectedCard(null)}
        onSave={handleUpdateCard}
        onDelete={handleDeleteCard}
      />

      <ConfirmDialog
        isOpen={Boolean(listToDelete)}
        title="Xóa cột"
        message={
          listToDelete
            ? `Bạn có chắc chắn muốn xóa cột "${listToDelete.title}"? Toàn bộ thẻ bên trong cột này cũng sẽ bị xóa.`
            : ''
        }
        confirmLabel="Xóa cột"
        isLoading={isDeletingList}
        onConfirm={handleConfirmDeleteList}
        onCancel={() => setListToDelete(null)}
      />
    </div>
  );
}
