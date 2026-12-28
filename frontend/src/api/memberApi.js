import apiClient from './client';

export async function getBoardMembers(boardId) {
  const response = await apiClient.get(`/api/boards/${boardId}/members`);
  return response.data;
}

export async function addBoardMember(boardId, data) {
  const response = await apiClient.post(`/api/boards/${boardId}/members`, data);
  return response.data;
}

export async function updateBoardMemberRole(boardId, userId, data) {
  const response = await apiClient.patch(`/api/boards/${boardId}/members/${userId}`, data);
  return response.data;
}

export async function removeBoardMember(boardId, userId) {
  await apiClient.delete(`/api/boards/${boardId}/members/${userId}`);
}
