import apiClient from './client';

export async function createCard(listId, data) {
  const response = await apiClient.post(`/api/lists/${listId}/cards`, data);
  return response.data;
}

export async function getCardById(cardId) {
  const response = await apiClient.get(`/api/cards/${cardId}`);
  return response.data;
}

export async function updateCard(cardId, data) {
  const response = await apiClient.put(`/api/cards/${cardId}`, data);
  return response.data;
}

export async function deleteCard(cardId) {
  await apiClient.delete(`/api/cards/${cardId}`);
}
