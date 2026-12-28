package com.taskboard.board.dto;

import com.taskboard.board.BoardMember;
import com.taskboard.board.BoardRole;
import com.taskboard.user.User;

import java.time.Instant;

public record BoardMemberResponse(
        Long userId,
        String email,
        String fullName,
        BoardRole role,
        Instant joinedAt
) {
    public static BoardMemberResponse from(BoardMember member) {
        User user = member.getUser();
        return new BoardMemberResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                member.getRole(),
                member.getJoinedAt()
        );
    }
}
