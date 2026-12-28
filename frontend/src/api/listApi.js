import apiClient from './client';

export async function getBoardLists(boardId) {
  const response = await apiClient.get(`/api/boards/${boardId}/lists`);
  return response.data;
}

export async function createList(boardId, data) {
  const response = await apiClient.post(`/api/boards/${boardId}/lists`, data);
  return response.data;
}

export async function updateList(listId, data) {
  const response = await apiClient.put(`/api/lists/${listId}`, data);
  return response.data;
}

export async function deleteList(listId) {
  await apiClient.delete(`/api/lists/${listId}`);
}
