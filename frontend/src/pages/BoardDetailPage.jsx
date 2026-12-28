import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  DndContext,
  DragOverlay,
  KeyboardSensor,
  PointerSensor,
  closestCorners,
  pointerWithin,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
import { sortableKeyboardCoordinates } from '@dnd-kit/sortable';
import { ArrowLeft, Plus, Users } from 'lucide-react';
import * as boardApi from '../api/boardApi';
import * as listApi from '../api/listApi';
import * as cardApi from '../api/cardApi';
import * as memberApi from '../api/memberApi';
import { useAuth } from '../context/AuthContext';
import {
  cloneLists,
  findCardLocation,
  moveCardOptimistically,
  parseDndId,
  toCardDndId,
} from '../utils/kanbanDnd';
import { getInitials, sortBoardMembers } from '../utils/cardMeta';
import Navbar from '../components/Navbar';
import ListColumn from '../components/ListColumn';
import CardItem from '../components/CardItem';
import CardModal from '../components/CardModal';
import BoardMembersModal from '../components/BoardMembersModal';
import ConfirmDialog from '../components/ConfirmDialog';

function shouldInsertAfter(active, over) {
  const translated = active?.rect?.current?.translated;
  if (!translated || !over?.rect) {
    return false;
  }
  const activeCenterY = translated.top + translated.height / 2;
  const overCenterY = over.rect.top + over.rect.height / 2;
  return activeCenterY > overCenterY;
}

export default function BoardDetailPage() {
  const { boardId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const [board, setBoard] = useState(null);
  const [lists, setLists] = useState([]);
  const [members, setMembers] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');

  const [newListTitle, setNewListTitle] = useState('');
  const [listError, setListError] = useState('');
  const [isCreatingList, setIsCreatingList] = useState(false);

  const [listToDelete, setListToDelete] = useState(null);
  const [isDeletingList, setIsDeletingList] = useState(false);

  const [selectedCard, setSelectedCard] = useState(null);
  const [isMembersModalOpen, setIsMembersModalOpen] = useState(false);

  const [activeCard, setActiveCard] = useState(null);
  const [isMovingCard, setIsMovingCard] = useState(false);
  const dragSnapshotRef = useRef(null);
  const listsRef = useRef(lists);
  listsRef.current = lists;

  const membersById = useMemo(() => {
    const map = {};
    for (const member of members) {
      map[member.userId] = member;
    }
    return map;
  }, [members]);

  const updateLists = useCallback((nextOrUpdater) => {
    const resolved =
      typeof nextOrUpdater === 'function'
        ? nextOrUpdater(listsRef.current)
        : nextOrUpdater;
    listsRef.current = resolved;
    setLists(resolved);
  }, []);

  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: {
        distance: 6,
      },
    }),
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
      keyboardCodes: {
        start: ['Space'],
        cancel: ['Escape'],
        end: ['Space'],
      },
    })
  );

  const collisionDetectionStrategy = useCallback((args) => {
    const pointerCollisions = pointerWithin(args);
    if (pointerCollisions.length === 0) {
      return closestCorners(args);
    }

    const cardCollisions = pointerCollisions.filter((item) =>
      String(item.id).startsWith('card-')
    );
    if (cardCollisions.length > 0) {
      return cardCollisions;
    }

    const firstListCollision = pointerCollisions[0];
    const parsedList = parseDndId(firstListCollision.id);
    if (!parsedList || parsedList.type !== 'list') {
      return pointerCollisions;
    }

    const targetList = listsRef.current.find((list) => list.id === parsedList.id);
    if (!targetList || targetList.cards.length === 0) {
      return pointerCollisions;
    }

    const cardIdsInList = new Set(targetList.cards.map((card) => toCardDndId(card.id)));
    const cardContainers = args.droppableContainers.filter((container) =>
      cardIdsInList.has(String(container.id))
    );
    const closestCardInList = closestCorners({
      ...args,
      droppableContainers: cardContainers,
    });

    return closestCardInList.length > 0 ? closestCardInList : pointerCollisions;
  }, []);

  useEffect(() => {
    let active = true;

    async function loadBoardData() {
      setIsLoading(true);
      setLoadError('');
      setActionError('');

      try {
        const [boardData, listsData, membersData] = await Promise.all([
          boardApi.getBoardById(boardId),
          listApi.getBoardLists(boardId),
          memberApi.getBoardMembers(boardId),
        ]);
        if (active) {
          setBoard(boardData);
          updateLists(listsData);
          setMembers(sortBoardMembers(membersData));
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
  }, [boardId, updateLists]);

  function handleDragStart({ active }) {
    if (isMovingCard) {
      return;
    }

    const parsedActive = parseDndId(active.id);
    if (!parsedActive || parsedActive.type !== 'card') {
      return;
    }

    const currentLists = listsRef.current;
    const location = findCardLocation(currentLists, parsedActive.id);
    if (!location) {
      return;
    }

    dragSnapshotRef.current = {
      lists: cloneLists(currentLists),
      cardId: parsedActive.id,
      sourceListId: location.listId,
      sourceIndex: location.index,
    };
    setActiveCard(location.card);
    setActionError('');
  }

  function handleDragOver({ active, over }) {
    if (!dragSnapshotRef.current || !over || active.id === over.id) {
      return;
    }

    const parsedActive = parseDndId(active.id);
    const parsedOver = parseDndId(over.id);
    if (!parsedActive || parsedActive.type !== 'card' || !parsedOver) {
      return;
    }

    const currentLists = listsRef.current;
    const activeLoc = findCardLocation(currentLists, parsedActive.id);
    if (!activeLoc) {
      return;
    }

    let overListId = null;
    if (parsedOver.type === 'list') {
      overListId = parsedOver.id;
    } else {
      const overLoc = findCardLocation(currentLists, parsedOver.id);
      overListId = overLoc ? overLoc.listId : null;
    }

    if (!overListId || activeLoc.listId === overListId) {
      return;
    }

    const insertAfter = shouldInsertAfter(active, over);
    const nextLists = moveCardOptimistically(
      currentLists,
      parsedActive.id,
      over.id,
      insertAfter
    );
    if (nextLists !== currentLists) {
      updateLists(nextLists);
    }
  }

  function handleDragCancel() {
    if (dragSnapshotRef.current) {
      updateLists(dragSnapshotRef.current.lists);
      dragSnapshotRef.current = null;
    }
    setActiveCard(null);
  }

  async function handleDragEnd({ active, over }) {
    const snapshot = dragSnapshotRef.current;
    dragSnapshotRef.current = null;
    setActiveCard(null);

    if (!snapshot) {
      return;
    }

    if (!over) {
      updateLists(snapshot.lists);
      return;
    }

    const insertAfter = shouldInsertAfter(active, over);
    const nextLists = moveCardOptimistically(
      listsRef.current,
      snapshot.cardId,
      over.id,
      insertAfter
    );

    const finalLocation = findCardLocation(nextLists, snapshot.cardId);
    if (!finalLocation) {
      updateLists(snapshot.lists);
      return;
    }

    const { listId: targetListId, index: targetIndex } = finalLocation;
    if (targetListId === snapshot.sourceListId && targetIndex === snapshot.sourceIndex) {
      updateLists(snapshot.lists);
      return;
    }

    updateLists(nextLists);
    setIsMovingCard(true);

    try {
      const movedCard = await cardApi.moveCard(snapshot.cardId, {
        targetListId,
        targetIndex,
      });

      updateLists((prev) =>
        prev.map((list) => ({
          ...list,
          cards: list.cards.map((card) =>
            card.id === movedCard.id ? movedCard : card
          ),
        }))
      );
    } catch (err) {
      updateLists(snapshot.lists);
      setActionError(
        err.message || 'Không thể di chuyển thẻ, đã khôi phục vị trí cũ'
      );
    } finally {
      setIsMovingCard(false);
    }
  }

  async function handleAddMember(payload) {
    const added = await memberApi.addBoardMember(boardId, payload);
    setMembers((prev) => sortBoardMembers([...prev, added]));
    return added;
  }

  async function handleUpdateMemberRole(targetUserId, payload) {
    const updated = await memberApi.updateBoardMemberRole(boardId, targetUserId, payload);
    setMembers((prev) =>
      sortBoardMembers(
        prev.map((member) => (member.userId === targetUserId ? updated : member))
      )
    );
    if (user && targetUserId === user.id) {
      setBoard((prev) => (prev ? { ...prev, myRole: updated.role } : prev));
    }
    return updated;
  }

  async function handleRemoveMember(targetUserId) {
    await memberApi.removeBoardMember(boardId, targetUserId);
    if (user && targetUserId === user.id) {
      setIsMembersModalOpen(false);
      navigate('/boards', { replace: true });
      return;
    }

    setMembers((prev) => prev.filter((member) => member.userId !== targetUserId));
    updateLists((prev) =>
      prev.map((list) => ({
        ...list,
        cards: list.cards.map((card) =>
          card.assigneeId === targetUserId ? { ...card, assigneeId: null } : card
        ),
      }))
    );
    setSelectedCard((prev) =>
      prev && prev.assigneeId === targetUserId ? { ...prev, assigneeId: null } : prev
    );
  }

  async function handleCreateList(event) {
    event.preventDefault();
    setListError('');
    setIsCreatingList(true);

    try {
      const created = await listApi.createList(boardId, { title: newListTitle });
      updateLists((prev) => [...prev, { ...created, cards: [] }]);
      setNewListTitle('');
    } catch (err) {
      setListError(err.fieldErrors?.title || err.message || 'Không thể tạo cột mới');
    } finally {
      setIsCreatingList(false);
    }
  }

  async function handleRenameList(listId, payload) {
    const updated = await listApi.updateList(listId, payload);
    updateLists((prev) =>
      prev.map((item) => (item.id === listId ? { ...item, ...updated } : item))
    );
  }

  async function handleConfirmDeleteList() {
    if (!listToDelete) return;

    setIsDeletingList(true);
    setActionError('');

    try {
      await listApi.deleteList(listToDelete.id);
      updateLists((prev) => prev.filter((item) => item.id !== listToDelete.id));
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
    updateLists((prev) =>
      prev.map((list) =>
        list.id === listId ? { ...list, cards: [...list.cards, createdCard] } : list
      )
    );
  }

  async function handleUpdateCard(cardId, payload) {
    const updatedCard = await cardApi.updateCard(cardId, payload);
    updateLists((prev) =>
      prev.map((list) => ({
        ...list,
        cards: list.cards.map((card) => (card.id === cardId ? updatedCard : card)),
      }))
    );
  }

  async function handleDeleteCard(cardId) {
    await cardApi.deleteCard(cardId);
    updateLists((prev) =>
      prev.map((list) => ({
        ...list,
        cards: list.cards.filter((card) => card.id !== cardId),
      }))
    );
    setSelectedCard(null);
  }

  const previewMembers = members.slice(0, 3);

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
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                        board.myRole === 'OWNER'
                          ? 'bg-indigo-50 text-indigo-700'
                          : 'bg-slate-100 text-slate-600'
                      }`}
                    >
                      {board.myRole}
                    </span>
                  </div>
                  {board.description && (
                    <p className="mt-1 text-sm text-slate-600">{board.description}</p>
                  )}
                </div>
              </div>

              <div className="flex items-center gap-2.5">
                {previewMembers.length > 0 && (
                  <div className="hidden items-center -space-x-2 sm:flex">
                    {previewMembers.map((member) => (
                      <span
                        key={member.userId}
                        title={`${member.fullName} (${member.role})`}
                        className="inline-flex h-7 w-7 items-center justify-center rounded-full border-2 border-white bg-indigo-100 text-[11px] font-semibold text-indigo-700"
                      >
                        {getInitials(member.fullName)}
                      </span>
                    ))}
                    {members.length > 3 && (
                      <span className="inline-flex h-7 w-7 items-center justify-center rounded-full border-2 border-white bg-slate-200 text-[11px] font-semibold text-slate-700">
                        +{members.length - 3}
                      </span>
                    )}
                  </div>
                )}

                <button
                  type="button"
                  onClick={() => setIsMembersModalOpen(true)}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 transition-colors hover:border-indigo-300 hover:bg-indigo-50 hover:text-indigo-700"
                >
                  <Users className="h-4 w-4" />
                  <span>Thành viên ({members.length})</span>
                </button>
              </div>
            </div>
          </div>

          <main className="mx-auto flex w-full max-w-7xl flex-1 flex-col px-4 py-6 sm:px-6">
            {actionError && (
              <div
                role="alert"
                className="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-2.5 text-sm text-red-700"
              >
                {actionError}
              </div>
            )}

            <DndContext
              sensors={sensors}
              collisionDetection={collisionDetectionStrategy}
              onDragStart={handleDragStart}
              onDragOver={handleDragOver}
              onDragEnd={handleDragEnd}
              onDragCancel={handleDragCancel}
            >
              <div className="flex flex-1 items-start gap-4 overflow-x-auto pb-6">
                {lists.map((list) => (
                  <ListColumn
                    key={list.id}
                    list={list}
                    membersById={membersById}
                    onRenameList={handleRenameList}
                    onDeleteList={setListToDelete}
                    onCreateCard={handleCreateCard}
                    onSelectCard={setSelectedCard}
                    isDragDisabled={isMovingCard}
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

              <DragOverlay>
                {activeCard ? (
                  <CardItem
                    card={activeCard}
                    assignee={
                      activeCard.assigneeId ? membersById[activeCard.assigneeId] || null : null
                    }
                    isOverlay
                  />
                ) : null}
              </DragOverlay>
            </DndContext>
          </main>
        </>
      )}

      <CardModal
        isOpen={Boolean(selectedCard)}
        card={selectedCard}
        members={members}
        onClose={() => setSelectedCard(null)}
        onSave={handleUpdateCard}
        onDelete={handleDeleteCard}
      />

      {board && (
        <BoardMembersModal
          isOpen={isMembersModalOpen}
          boardTitle={board.title}
          members={members}
          currentUserId={user?.id}
          myRole={board.myRole}
          onClose={() => setIsMembersModalOpen(false)}
          onAddMember={handleAddMember}
          onUpdateRole={handleUpdateMemberRole}
          onRemoveMember={handleRemoveMember}
        />
      )}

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
