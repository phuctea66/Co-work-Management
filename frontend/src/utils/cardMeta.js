const TWENTY_FOUR_HOURS_MS = 24 * 60 * 60 * 1000;

function pad2(value) {
  return String(value).padStart(2, '0');
}

export function getInitials(fullName) {
  if (!fullName || typeof fullName !== 'string') {
    return '?';
  }
  const parts = fullName
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (parts.length === 0) {
    return '?';
  }
  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase();
  }
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export function toDateTimeLocalValue(isoString) {
  if (!isoString) {
    return '';
  }
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const year = date.getFullYear();
  const month = pad2(date.getMonth() + 1);
  const day = pad2(date.getDate());
  const hours = pad2(date.getHours());
  const minutes = pad2(date.getMinutes());
  return `${year}-${month}-${day}T${hours}:${minutes}`;
}

export function fromDateTimeLocalValue(localValue) {
  if (!localValue || typeof localValue !== 'string' || !localValue.trim()) {
    return null;
  }
  const date = new Date(localValue);
  if (Number.isNaN(date.getTime())) {
    return null;
  }
  return date.toISOString();
}

export function getDueDateMeta(isoString, now = new Date()) {
  if (!isoString) {
    return null;
  }
  const dueDate = new Date(isoString);
  if (Number.isNaN(dueDate.getTime())) {
    return null;
  }

  const sameYear = dueDate.getFullYear() === now.getFullYear();
  const datePart = dueDate.toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    ...(sameYear ? {} : { year: 'numeric' }),
  });
  const timePart = dueDate.toLocaleTimeString('vi-VN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  });
  const label = `${datePart} ${timePart}`;

  const diffMs = dueDate.getTime() - now.getTime();
  let status = 'normal';
  if (diffMs < 0) {
    status = 'overdue';
  } else if (diffMs <= TWENTY_FOUR_HOURS_MS) {
    status = 'soon';
  }

  return { label, status };
}

export function sortBoardMembers(members) {
  return [...members].sort((a, b) => {
    const roleRankA = a.role === 'OWNER' ? 0 : 1;
    const roleRankB = b.role === 'OWNER' ? 0 : 1;
    if (roleRankA !== roleRankB) {
      return roleRankA - roleRankB;
    }

    const joinedA = a.joinedAt ? new Date(a.joinedAt).getTime() : 0;
    const joinedB = b.joinedAt ? new Date(b.joinedAt).getTime() : 0;
    if (joinedA !== joinedB) {
      return joinedA - joinedB;
    }

    return (a.userId || 0) - (b.userId || 0);
  });
}
