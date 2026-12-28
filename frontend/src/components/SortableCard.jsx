import { useSortable } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import { toCardDndId } from '../utils/kanbanDnd';
import CardItem from './CardItem';

export default function SortableCard({
  card,
  assignee = null,
  onSelectCard,
  disabled = false,
}) {
  const {
    attributes,
    listeners,
    setNodeRef,
    transform,
    transition,
    isDragging,
  } = useSortable({
    id: toCardDndId(card.id),
    data: {
      type: 'card',
      cardId: card.id,
      listId: card.listId,
    },
    disabled,
  });

  const style = {
    transform: CSS.Transform.toString(transform),
    transition,
  };

  function handleClick() {
    if (!isDragging && onSelectCard) {
      onSelectCard(card);
    }
  }

  function handleKeyDown(event) {
    if (listeners?.onKeyDown) {
      listeners.onKeyDown(event);
    }
    if (!event.defaultPrevented && event.key === 'Enter' && !isDragging && onSelectCard) {
      onSelectCard(card);
    }
  }

  return (
    <div
      ref={setNodeRef}
      style={style}
      {...attributes}
      {...listeners}
      onClick={handleClick}
      onKeyDown={handleKeyDown}
      data-card-id={card.id}
      className="touch-none select-none focus:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500 rounded-lg"
    >
      <CardItem card={card} assignee={assignee} isDragging={isDragging} />
    </div>
  );
}
