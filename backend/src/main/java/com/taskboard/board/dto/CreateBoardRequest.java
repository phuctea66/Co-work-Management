package com.taskboard.board.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBoardRequest(
        @NotBlank(message = "Tiêu đề bảng không được để trống")
        @Size(max = 150, message = "Tiêu đề bảng không được vượt quá 150 ký tự")
        String title,

        @Size(max = 5000, message = "Mô tả bảng không được vượt quá 5000 ký tự")
        String description
) {
    public CreateBoardRequest {
        if (title != null) {
            title = title.trim();
        }
        if (description != null) {
            String trimmed = description.trim();
            description = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
