package com.taskboard.list.dto;

import com.taskboard.list.BoardList;

import java.time.Instant;

public record ListResponse(
        Long id,
        Long boardId,
        String title,
        Long position,
        Instant createdAt,
        Instant updatedAt
) {
    public static ListResponse from(BoardList list) {
        return new ListResponse(
                list.getId(),
                list.getBoard().getId(),
                list.getTitle(),
                list.getPosition(),
                list.getCreatedAt(),
                list.getUpdatedAt()
        );
    }
}
