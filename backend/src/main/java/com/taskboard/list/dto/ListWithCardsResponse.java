package com.taskboard.list.dto;

import com.taskboard.card.dto.CardResponse;
import com.taskboard.list.BoardList;

import java.time.Instant;
import java.util.List;

public record ListWithCardsResponse(
        Long id,
        Long boardId,
        String title,
        Long position,
        Instant createdAt,
        Instant updatedAt,
        List<CardResponse> cards
) {
    public static ListWithCardsResponse from(BoardList list, List<CardResponse> cards) {
        return new ListWithCardsResponse(
                list.getId(),
                list.getBoard().getId(),
                list.getTitle(),
                list.getPosition(),
                list.getCreatedAt(),
                list.getUpdatedAt(),
                cards
        );
    }
}
