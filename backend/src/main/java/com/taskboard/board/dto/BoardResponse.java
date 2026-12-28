package com.taskboard.board.dto;

import com.taskboard.board.Board;
import com.taskboard.board.BoardRole;

import java.time.Instant;

public record BoardResponse(
        Long id,
        String title,
        String description,
        Long ownerId,
        BoardRole myRole,
        Instant createdAt,
        Instant updatedAt
) {
    public static BoardResponse from(Board board, BoardRole myRole) {
        return new BoardResponse(
                board.getId(),
                board.getTitle(),
                board.getDescription(),
                board.getOwner().getId(),
                myRole,
                board.getCreatedAt(),
                board.getUpdatedAt()
        );
    }
}
