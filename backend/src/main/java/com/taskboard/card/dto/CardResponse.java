package com.taskboard.card.dto;

import com.taskboard.card.Card;

import java.time.Instant;

public record CardResponse(
        Long id,
        Long listId,
        String title,
        String description,
        Long position,
        Long assigneeId,
        Instant dueDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static CardResponse from(Card card) {
        return new CardResponse(
                card.getId(),
                card.getList().getId(),
                card.getTitle(),
                card.getDescription(),
                card.getPosition(),
                card.getAssignee() != null ? card.getAssignee().getId() : null,
                card.getDueDate(),
                card.getCreatedAt(),
                card.getUpdatedAt()
        );
    }
}
