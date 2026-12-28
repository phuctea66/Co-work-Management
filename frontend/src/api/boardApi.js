import apiClient from './client';

export async function getBoards() {
  const response = await apiClient.get('/api/boards');
  return response.data;
}

export async function getBoardById(boardId) {
  const response = await apiClient.get(`/api/boards/${boardId}`);
  return response.data;
}

export async function createBoard(data) {
  const response = await apiClient.post('/api/boards', data);
  return response.data;
}

export async function updateBoard(boardId, data) {
  const response = await apiClient.put(`/api/boards/${boardId}`, data);
  return response.data;
}

export async function deleteBoard(boardId) {
  await apiClient.delete(`/api/boards/${boardId}`);
}
