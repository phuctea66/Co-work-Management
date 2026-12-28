import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Pencil, Plus, Trash2, X } from 'lucide-react';
import * as boardApi from '../api/boardApi';
import Navbar from '../components/Navbar';
import ConfirmDialog from '../components/ConfirmDialog';

export default function BoardsPage() {
  const [boards, setBoards] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [pageError, setPageError] = useState('');

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [createError, setCreateError] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState({});
  const [isCreating, setIsCreating] = useState(false);

  const [editingBoard, setEditingBoard] = useState(null);
  const [editTitle, setEditTitle] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [editError, setEditError] = useState('');
  const [editFieldErrors, setEditFieldErrors] = useState({});
  const [isUpdating, setIsUpdating] = useState(false);

  const [boardToDelete, setBoardToDelete] = useState(null);
  const [isDeleting, setIsDeleting] = useState(false);

  useEffect(() => {
    let active = true;

    async function loadBoards() {
      setIsLoading(true);
      setPageError('');
      try {
        const data = await boardApi.getBoards();
        if (active) {
          setBoards(data);
        }
      } catch (err) {
        if (active) {
          setPageError(err.message || 'Không thể tải danh sách bảng');
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    loadBoards();
    return () => {
      active = false;
    };
  }, []);

  async function handleCreateBoard(event) {
    event.preventDefault();
    setCreateError('');
    setCreateFieldErrors({});
    setIsCreating(true);

    try {
      const created = await boardApi.createBoard({ title, description });
      setBoards((prev) => [created, ...prev]);
      setTitle('');
      setDescription('');
    } catch (err) {
      setCreateError(err.message || 'Không thể tạo bảng mới');
      setCreateFieldErrors(err.fieldErrors || {});
    } finally {
      setIsCreating(false);
    }
  }

  function openEditModal(board) {
    setEditingBoard(board);
    setEditTitle(board.title || '');
    setEditDescription(board.description || '');
    setEditError('');
    setEditFieldErrors({});
  }

  async function handleUpdateBoard(event) {
    event.preventDefault();
    if (!editingBoard) return;

    setEditError('');
    setEditFieldErrors({});
    setIsUpdating(true);

    try {
      const updated = await boardApi.updateBoard(editingBoard.id, {
        title: editTitle,
        description: editDescription,
      });
      setBoards((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      setEditingBoard(null);
    } catch (err) {
      setEditError(err.message || 'Không thể cập nhật bảng');
      setEditFieldErrors(err.fieldErrors || {});
    } finally {
      setIsUpdating(false);
    }
  }

  async function handleConfirmDelete() {
    if (!boardToDelete) return;

    setIsDeleting(true);
    setPageError('');

    try {
      await boardApi.deleteBoard(boardToDelete.id);
      setBoards((prev) => prev.filter((item) => item.id !== boardToDelete.id));
      setBoardToDelete(null);
    } catch (err) {
      setPageError(err.message || 'Không thể xóa bảng');
      setBoardToDelete(null);
    } finally {
      setIsDeleting(false);
    }
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
        <div className="mb-8">
          <h1 className="text-2xl font-bold text-slate-900">Các bảng của tôi</h1>
          <p className="mt-1 text-sm text-slate-500">
            Tạo và quản lý các bảng Kanban của nhóm bạn
          </p>
        </div>

        <section className="mb-8 rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">Tạo bảng mới</h2>

          {createError && (
            <div className="mt-3 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2 text-sm text-red-700">
              {createError}
            </div>
          )}

          <form onSubmit={handleCreateBoard} className="mt-4 grid gap-3 sm:grid-cols-12">
            <div className="sm:col-span-4">
              <input
                type="text"
                value={title}
                onChange={(event) => setTitle(event.target.value)}
                disabled={isCreating}
                maxLength={150}
                placeholder="Tiêu đề bảng (bắt buộc)"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
              />
              {createFieldErrors.title && (
                <p className="mt-1 text-xs text-red-600">{createFieldErrors.title}</p>
              )}
            </div>

            <div className="sm:col-span-6">
              <input
                type="text"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                disabled={isCreating}
                maxLength={5000}
                placeholder="Mô tả ngắn (tùy chọn)"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
              />
              {createFieldErrors.description && (
                <p className="mt-1 text-xs text-red-600">{createFieldErrors.description}</p>
              )}
            </div>

            <div className="sm:col-span-2">
              <button
                type="submit"
                disabled={isCreating}
                className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Plus className="h-4 w-4" />
                <span>{isCreating ? 'Đang tạo...' : 'Tạo bảng'}</span>
              </button>
            </div>
          </form>
        </section>

        {pageError && (
          <div className="mb-6 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
            {pageError}
          </div>
        )}

        {isLoading ? (
          <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
            Đang tải danh sách bảng...
          </div>
        ) : boards.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-12 text-center">
            <p className="text-base font-medium text-slate-700">Chưa có bảng nào</p>
            <p className="mt-1 text-sm text-slate-500">
              Hãy tạo bảng Kanban đầu tiên ở biểu mẫu phía trên.
            </p>
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {boards.map((board) => (
              <div
                key={board.id}
                className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-xs transition-all hover:border-indigo-300 hover:shadow-sm"
              >
                <Link to={`/boards/${board.id}`} className="block flex-1">
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="text-base font-semibold text-slate-900 break-words">
                      {board.title}
                    </h3>
                    <span
                      className={`shrink-0 rounded-full px-2 py-0.5 text-xs font-medium ${
                        board.myRole === 'OWNER'
                          ? 'bg-indigo-50 text-indigo-700'
                          : 'bg-slate-100 text-slate-600'
                      }`}
                    >
                      {board.myRole}
                    </span>
                  </div>
                  <p className="mt-2 line-clamp-2 text-sm text-slate-600">
                    {board.description || 'Không có mô tả'}
                  </p>
                </Link>

                <div className="mt-4 flex items-center justify-end gap-1.5 border-t border-slate-100 pt-3">
                  <button
                    type="button"
                    onClick={() => openEditModal(board)}
                    aria-label={`Sửa bảng ${board.title}`}
                    className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                    <span>Sửa</span>
                  </button>

                  {board.myRole === 'OWNER' && (
                    <button
                      type="button"
                      onClick={() => setBoardToDelete(board)}
                      aria-label={`Xóa bảng ${board.title}`}
                      className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium text-red-600 transition-colors hover:bg-red-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      <span>Xóa</span>
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </main>

      {editingBoard && (
        <div
          className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => {
            if (!isUpdating) {
              setEditingBoard(null);
            }
          }}
        >
          <div
            className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h2 className="text-base font-semibold text-slate-900">Chỉnh sửa bảng</h2>
              <button
                type="button"
                disabled={isUpdating}
                onClick={() => setEditingBoard(null)}
                aria-label="Đóng"
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700 disabled:opacity-50"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {editError && (
              <div className="mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                {editError}
              </div>
            )}

            <form onSubmit={handleUpdateBoard} className="mt-4 space-y-4">
              <div>
                <label htmlFor="edit-board-title" className="block text-sm font-medium text-slate-700">
                  Tiêu đề bảng
                </label>
                <input
                  id="edit-board-title"
                  type="text"
                  value={editTitle}
                  onChange={(event) => setEditTitle(event.target.value)}
                  disabled={isUpdating}
                  maxLength={150}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                />
                {editFieldErrors.title && (
                  <p className="mt-1 text-xs text-red-600">{editFieldErrors.title}</p>
                )}
              </div>

              <div>
                <label htmlFor="edit-board-desc" className="block text-sm font-medium text-slate-700">
                  Mô tả
                </label>
                <textarea
                  id="edit-board-desc"
                  rows={3}
                  value={editDescription}
                  onChange={(event) => setEditDescription(event.target.value)}
                  disabled={isUpdating}
                  maxLength={5000}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                />
                {editFieldErrors.description && (
                  <p className="mt-1 text-xs text-red-600">{editFieldErrors.description}</p>
                )}
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  disabled={isUpdating}
                  onClick={() => setEditingBoard(null)}
                  className="rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={isUpdating}
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
                >
                  {isUpdating ? 'Đang lưu...' : 'Lưu thay đổi'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <ConfirmDialog
        isOpen={Boolean(boardToDelete)}
        title="Xóa bảng"
        message={
          boardToDelete
            ? `Bạn có chắc chắn muốn xóa bảng "${boardToDelete.title}"? Toàn bộ cột và thẻ trong bảng cũng sẽ bị xóa.`
            : ''
        }
        confirmLabel="Xóa bảng"
        isLoading={isDeleting}
        onConfirm={handleConfirmDelete}
        onCancel={() => setBoardToDelete(null)}
      />
    </div>
  );
}
