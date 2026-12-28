import { arrayMove } from '@dnd-kit/sortable';

const LIST_PREFIX = 'list-';
const CARD_PREFIX = 'card-';

export function toListDndId(listId) {
  return `${LIST_PREFIX}${listId}`;
}

export function toCardDndId(cardId) {
  return `${CARD_PREFIX}${cardId}`;
}

export function parseDndId(dndId) {
  if (dndId === null || dndId === undefined) {
    return null;
  }

  const raw = String(dndId);
  if (raw.startsWith(LIST_PREFIX)) {
    const idPart = raw.slice(LIST_PREFIX.length);
    return /^\d+$/.test(idPart) ? { type: 'list', id: Number(idPart) } : null;
  }

  if (raw.startsWith(CARD_PREFIX)) {
    const idPart = raw.slice(CARD_PREFIX.length);
    return /^\d+$/.test(idPart) ? { type: 'card', id: Number(idPart) } : null;
  }

  return null;
}

export function cloneLists(lists) {
  return lists.map((list) => ({
    ...list,
    cards: list.cards.map((card) => ({ ...card })),
  }));
}

export function findCardLocation(lists, cardId) {
  for (const list of lists) {
    const index = list.cards.findIndex((card) => card.id === cardId);
    if (index !== -1) {
      return {
        listId: list.id,
        index,
        card: list.cards[index],
      };
    }
  }
  return null;
}

export function moveCardOptimistically(lists, activeCardId, overDndId, insertAfter = false) {
  const parsedOver = parseDndId(overDndId);
  if (!parsedOver) {
    return lists;
  }

  const sourceLoc = findCardLocation(lists, activeCardId);
  if (!sourceLoc) {
    return lists;
  }

  let targetListId = null;
  let targetIndex = 0;

  if (parsedOver.type === 'list') {
    const targetList = lists.find((list) => list.id === parsedOver.id);
    if (!targetList) {
      return lists;
    }
    targetListId = targetList.id;
    targetIndex =
      sourceLoc.listId === targetListId
        ? Math.max(0, targetList.cards.length - 1)
        : targetList.cards.length;
  } else {
    if (parsedOver.id === activeCardId) {
      return lists;
    }
    const overLoc = findCardLocation(lists, parsedOver.id);
    if (!overLoc) {
      return lists;
    }
    targetListId = overLoc.listId;
    if (sourceLoc.listId === targetListId) {
      targetIndex = overLoc.index;
    } else {
      targetIndex = insertAfter ? overLoc.index + 1 : overLoc.index;
    }
  }

  if (sourceLoc.listId === targetListId) {
    if (sourceLoc.index === targetIndex) {
      return lists;
    }
    return lists.map((list) => {
      if (list.id !== targetListId) {
        return list;
      }
      return {
        ...list,
        cards: arrayMove(list.cards, sourceLoc.index, targetIndex),
      };
    });
  }

  const movedCard = {
    ...sourceLoc.card,
    listId: targetListId,
  };

  return lists.map((list) => {
    if (list.id === sourceLoc.listId) {
      return {
        ...list,
        cards: list.cards.filter((card) => card.id !== activeCardId),
      };
    }

    if (list.id === targetListId) {
      const nextCards = [...list.cards];
      const clampedIndex = Math.min(Math.max(0, targetIndex), nextCards.length);
      nextCards.splice(clampedIndex, 0, movedCard);
      return {
        ...list,
        cards: nextCards,
      };
    }

    return list;
  });
}
