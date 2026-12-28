import { useEffect, useState } from 'react';
import { Trash2, X } from 'lucide-react';
import ConfirmDialog from './ConfirmDialog';

export default function CardModal({ isOpen, card, onClose, onSave, onDelete }) {
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [isSaving, setIsSaving] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [isConfirmOpen, setIsConfirmOpen] = useState(false);

  useEffect(() => {
    if (isOpen && card) {
      setTitle(card.title || '');
      setDescription(card.description || '');
      setError('');
      setFieldErrors({});
      setIsConfirmOpen(false);
    }
  }, [isOpen, card]);

  useEffect(() => {
    if (!isOpen) return undefined;

    function handleKeyDown(event) {
      if (event.key === 'Escape' && !isSaving && !isDeleting && !isConfirmOpen) {
        onClose();
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isSaving, isDeleting, isConfirmOpen, onClose]);

  if (!isOpen || !card) {
    return null;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setFieldErrors({});
    setIsSaving(true);

    try {
      await onSave(card.id, { title, description });
      onClose();
    } catch (err) {
      setError(err.message || 'Không thể cập nhật thẻ');
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setIsSaving(false);
    }
  }

  async function handleConfirmDelete() {
    setError('');
    setIsDeleting(true);

    try {
      await onDelete(card.id);
      setIsConfirmOpen(false);
      onClose();
    } catch (err) {
      setError(err.message || 'Không thể xóa thẻ');
      setIsConfirmOpen(false);
    } finally {
      setIsDeleting(false);
    }
  }

  return (
    <>
      <div
        className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/50 p-4"
        role="dialog"
        aria-modal="true"
        aria-labelledby="card-modal-title"
        onClick={() => {
          if (!isSaving && !isDeleting && !isConfirmOpen) {
            onClose();
          }
        }}
      >
        <div
          className="w-full max-w-lg rounded-xl border border-slate-200 bg-white p-6 shadow-xl"
          onClick={(event) => event.stopPropagation()}
        >
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <h2 id="card-modal-title" className="text-lg font-semibold text-slate-900">
              Chi tiết thẻ
            </h2>
            <button
              type="button"
              disabled={isSaving || isDeleting}
              onClick={onClose}
              aria-label="Đóng"
              className="rounded-lg p-1.5 text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          {error && (
            <div className="mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-4 space-y-4">
            <div>
              <label htmlFor="card-title-input" className="block text-sm font-medium text-slate-700">
                Tiêu đề thẻ
              </label>
              <input
                id="card-title-input"
                type="text"
                value={title}
                onChange={(event) => setTitle(event.target.value)}
                disabled={isSaving || isDeleting}
                maxLength={200}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                placeholder="Nhập tiêu đề thẻ"
              />
              {fieldErrors.title && (
                <p className="mt-1 text-xs text-red-600">{fieldErrors.title}</p>
              )}
            </div>

            <div>
              <label htmlFor="card-desc-input" className="block text-sm font-medium text-slate-700">
                Mô tả
              </label>
              <textarea
                id="card-desc-input"
                rows={4}
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                disabled={isSaving || isDeleting}
                maxLength={10000}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                placeholder="Thêm mô tả chi tiết cho thẻ (tùy chọn)"
              />
              {fieldErrors.description && (
                <p className="mt-1 text-xs text-red-600">{fieldErrors.description}</p>
              )}
            </div>

            <div className="flex items-center justify-between border-t border-slate-100 pt-4">
              <button
                type="button"
                disabled={isSaving || isDeleting}
                onClick={() => setIsConfirmOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-2 text-sm font-medium text-red-600 transition-colors hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Trash2 className="h-4 w-4" />
                <span>Xóa thẻ</span>
              </button>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={isSaving || isDeleting}
                  onClick={onClose}
                  className="rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  Đóng
                </button>
                <button
                  type="submit"
                  disabled={isSaving || isDeleting}
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {isSaving ? 'Đang lưu...' : 'Lưu thay đổi'}
                </button>
              </div>
            </div>
          </form>
        </div>
      </div>

      <ConfirmDialog
        isOpen={isConfirmOpen}
        title="Xóa thẻ"
        message={`Bạn có chắc chắn muốn xóa thẻ "${card.title}" không? Hành động này không thể hoàn tác.`}
        confirmLabel="Xóa thẻ"
        isLoading={isDeleting}
        onConfirm={handleConfirmDelete}
        onCancel={() => setIsConfirmOpen(false)}
      />
    </>
  );
}
