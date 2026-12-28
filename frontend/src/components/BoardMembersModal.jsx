import { useEffect, useState } from 'react';
import { Crown, LogOut, Trash2, UserPlus, Users, X } from 'lucide-react';
import { getInitials } from '../utils/cardMeta';
import ConfirmDialog from './ConfirmDialog';

export default function BoardMembersModal({
  isOpen,
  boardTitle,
  members = [],
  currentUserId,
  myRole,
  onClose,
  onAddMember,
  onUpdateRole,
  onRemoveMember,
}) {
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState('MEMBER');
  const [inviteError, setInviteError] = useState('');
  const [inviteSuccess, setInviteSuccess] = useState('');
  const [isInviting, setIsInviting] = useState(false);

  const [actionError, setActionError] = useState('');
  const [updatingUserId, setUpdatingUserId] = useState(null);
  const [memberToRemove, setMemberToRemove] = useState(null);
  const [isRemoving, setIsRemoving] = useState(false);

  const isBusy = isInviting || updatingUserId !== null || isRemoving;

  useEffect(() => {
    if (isOpen) {
      setInviteEmail('');
      setInviteRole('MEMBER');
      setInviteError('');
      setInviteSuccess('');
      setActionError('');
      setUpdatingUserId(null);
      setMemberToRemove(null);
      setIsRemoving(false);
    }
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen) return undefined;

    function handleKeyDown(event) {
      if (event.key === 'Escape' && !isBusy && !memberToRemove) {
        onClose();
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isBusy, memberToRemove, onClose]);

  if (!isOpen) {
    return null;
  }

  const isOwner = myRole === 'OWNER';
  const ownerCount = members.filter((member) => member.role === 'OWNER').length;

  async function handleInviteSubmit(event) {
    event.preventDefault();
    setInviteError('');
    setInviteSuccess('');
    setActionError('');
    setIsInviting(true);

    try {
      const added = await onAddMember({ email: inviteEmail, role: inviteRole });
      setInviteEmail('');
      setInviteRole('MEMBER');
      setInviteSuccess(`Đã thêm ${added.fullName} vào bảng`);
    } catch (err) {
      setInviteError(err.fieldErrors?.email || err.message || 'Không thể mời thành viên');
    } finally {
      setIsInviting(false);
    }
  }

  async function handleRoleChange(member, nextRole) {
    if (member.role === nextRole) return;
    setActionError('');
    setInviteSuccess('');
    setUpdatingUserId(member.userId);

    try {
      await onUpdateRole(member.userId, { role: nextRole });
    } catch (err) {
      setActionError(err.message || 'Không thể cập nhật vai trò thành viên');
    } finally {
      setUpdatingUserId(null);
    }
  }

  async function handleConfirmRemove() {
    if (!memberToRemove) return;
    setActionError('');
    setInviteSuccess('');
    setIsRemoving(true);

    try {
      await onRemoveMember(memberToRemove.userId);
      setMemberToRemove(null);
    } catch (err) {
      setActionError(err.message || 'Không thể xóa thành viên khỏi bảng');
      setMemberToRemove(null);
    } finally {
      setIsRemoving(false);
    }
  }

  const isSelfRemove = Boolean(memberToRemove && memberToRemove.userId === currentUserId);

  return (
    <>
      <div
        className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/50 p-4"
        role="dialog"
        aria-modal="true"
        aria-labelledby="board-members-modal-title"
        onClick={() => {
          if (!isBusy && !memberToRemove) {
            onClose();
          }
        }}
      >
        <div
          className="flex max-h-[85vh] w-full max-w-xl flex-col rounded-xl border border-slate-200 bg-white shadow-xl"
          onClick={(event) => event.stopPropagation()}
        >
          <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
            <div className="flex items-center gap-2.5 min-w-0">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
                <Users className="h-5 w-5" />
              </div>
              <div className="min-w-0">
                <h2
                  id="board-members-modal-title"
                  className="truncate text-base font-semibold text-slate-900"
                >
                  Thành viên bảng ({members.length})
                </h2>
                <p className="truncate text-xs text-slate-500">{boardTitle}</p>
              </div>
            </div>

            <button
              type="button"
              disabled={isBusy}
              onClick={onClose}
              aria-label="Đóng"
              className="rounded-lg p-1.5 text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          <div className="flex-1 overflow-y-auto px-6 py-4 space-y-5">
            {isOwner && (
              <form
                onSubmit={handleInviteSubmit}
                className="rounded-lg border border-slate-200 bg-slate-50 p-3.5 space-y-2.5"
                noValidate
              >
                <div className="flex items-center gap-1.5 text-sm font-medium text-slate-800">
                  <UserPlus className="h-4 w-4 text-indigo-600" />
                  <span>Mời thành viên mới</span>
                </div>

                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    type="email"
                    value={inviteEmail}
                    onChange={(event) => setInviteEmail(event.target.value)}
                    disabled={isInviting}
                    placeholder="Nhập email thành viên..."
                    aria-label="Email thành viên"
                    className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                  />
                  <select
                    value={inviteRole}
                    onChange={(event) => setInviteRole(event.target.value)}
                    disabled={isInviting}
                    aria-label="Vai trò khi mời"
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:bg-slate-100"
                  >
                    <option value="MEMBER">MEMBER</option>
                    <option value="OWNER">OWNER</option>
                  </select>
                  <button
                    type="submit"
                    disabled={isInviting}
                    className="inline-flex shrink-0 items-center justify-center rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    {isInviting ? 'Đang mời...' : 'Mời'}
                  </button>
                </div>

                {inviteError && (
                  <div
                    role="alert"
                    className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700"
                  >
                    {inviteError}
                  </div>
                )}
                {inviteSuccess && (
                  <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-700">
                    {inviteSuccess}
                  </div>
                )}
              </form>
            )}

            {actionError && (
              <div
                role="alert"
                className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
              >
                {actionError}
              </div>
            )}

            <div className="divide-y divide-slate-100 rounded-lg border border-slate-200 bg-white">
              {members.map((member) => {
                const isSelf = member.userId === currentUserId;
                const isSoleOwner = member.role === 'OWNER' && ownerCount <= 1;
                const isUpdatingThis = updatingUserId === member.userId;

                return (
                  <div
                    key={member.userId}
                    data-member-id={member.userId}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                  >
                    <div className="flex min-w-0 flex-1 items-center gap-3">
                      <div
                        className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-xs font-semibold ${
                          member.role === 'OWNER'
                            ? 'bg-indigo-100 text-indigo-700'
                            : 'bg-slate-100 text-slate-700'
                        }`}
                      >
                        {getInitials(member.fullName)}
                      </div>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-1.5">
                          <span className="truncate text-sm font-medium text-slate-900">
                            {member.fullName}
                          </span>
                          {isSelf && (
                            <span className="shrink-0 rounded-full bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-600">
                              Bạn
                            </span>
                          )}
                          {member.role === 'OWNER' && (
                            <Crown
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0 text-amber-500"
                            />
                          )}
                        </div>
                        <p className="truncate text-xs text-slate-500">{member.email}</p>
                      </div>
                    </div>

                    <div className="flex shrink-0 items-center gap-2">
                      {isOwner ? (
                        <select
                          value={member.role}
                          onChange={(event) => handleRoleChange(member, event.target.value)}
                          disabled={isSoleOwner || isUpdatingThis || isRemoving}
                          aria-label={`Vai trò của ${member.fullName}`}
                          title={
                            isSoleOwner
                              ? 'Bảng phải có ít nhất một chủ sở hữu'
                              : 'Đổi vai trò thành viên'
                          }
                          className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 focus:outline-none disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400"
                        >
                          <option value="OWNER">OWNER</option>
                          <option value="MEMBER">MEMBER</option>
                        </select>
                      ) : (
                        <span
                          className={`rounded-full px-2.5 py-1 text-xs font-medium ${
                            member.role === 'OWNER'
                              ? 'bg-indigo-50 text-indigo-700'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          {member.role}
                        </span>
                      )}

                      {isSelf ? (
                        <button
                          type="button"
                          disabled={isSoleOwner || isBusy}
                          onClick={() => setMemberToRemove(member)}
                          title={
                            isSoleOwner
                              ? 'Bảng phải có ít nhất một chủ sở hữu'
                              : 'Rời khỏi bảng này'
                          }
                          className="inline-flex items-center gap-1 rounded-lg border border-red-200 bg-white px-2.5 py-1.5 text-xs font-medium text-red-600 transition-colors hover:bg-red-50 disabled:cursor-not-allowed disabled:border-slate-200 disabled:text-slate-400 disabled:hover:bg-white"
                        >
                          <LogOut className="h-3.5 w-3.5" />
                          <span>Rời bảng</span>
                        </button>
                      ) : isOwner ? (
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => setMemberToRemove(member)}
                          aria-label={`Xóa thành viên ${member.fullName}`}
                          className="rounded-lg p-1.5 text-slate-400 transition-colors hover:bg-red-50 hover:text-red-600 disabled:cursor-not-allowed disabled:opacity-50"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      ) : null}
                    </div>
                  </div>
                );
              })}
            </div>

            {isOwner && ownerCount <= 1 && (
              <p className="text-xs text-slate-500">
                Bạn hiện là chủ sở hữu (OWNER) duy nhất của bảng. Hãy thăng quyền một thành viên khác lên OWNER trước khi hạ quyền hoặc rời bảng.
              </p>
            )}
          </div>
        </div>
      </div>

      <ConfirmDialog
        isOpen={Boolean(memberToRemove)}
        title={isSelfRemove ? 'Rời khỏi bảng' : 'Xóa thành viên khỏi bảng'}
        message={
          memberToRemove
            ? isSelfRemove
              ? `Bạn có chắc chắn muốn rời khỏi bảng "${boardTitle}"? Bạn sẽ mất quyền truy cập bảng và các thẻ đang giao cho bạn trong bảng sẽ được gỡ người phụ trách.`
              : `Bạn có chắc chắn muốn xóa ${memberToRemove.fullName} khỏi bảng? Các thẻ đang giao cho người này trong bảng sẽ được tự động gỡ người phụ trách.`
            : ''
        }
        confirmLabel={isSelfRemove ? 'Rời bảng' : 'Xóa thành viên'}
        isLoading={isRemoving}
        onConfirm={handleConfirmRemove}
        onCancel={() => setMemberToRemove(null)}
      />
    </>
  );
}
