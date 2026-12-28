package com.taskboard.board.dto;

import com.taskboard.board.BoardRole;
import jakarta.validation.constraints.NotNull;

public record UpdateBoardMemberRoleRequest(
        @NotNull(message = "Vai trò không được để trống")
        BoardRole role
) {
}
