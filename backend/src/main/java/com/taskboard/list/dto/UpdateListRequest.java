package com.taskboard.list.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateListRequest(
        @NotBlank(message = "Tiêu đề cột không được để trống")
        @Size(max = 150, message = "Tiêu đề cột không được vượt quá 150 ký tự")
        String title
) {
    public UpdateListRequest {
        if (title != null) {
            title = title.trim();
        }
    }
}
