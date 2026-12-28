package com.taskboard.card.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UpdateCardRequest(
        @NotBlank(message = "Tiêu đề thẻ không được để trống")
        @Size(max = 200, message = "Tiêu đề thẻ không được vượt quá 200 ký tự")
        String title,

        @Size(max = 10000, message = "Mô tả thẻ không được vượt quá 10000 ký tự")
        String description,

        Long assigneeId,

        Instant dueDate
) {
    public UpdateCardRequest {
        if (title != null) {
            title = title.trim();
        }
        if (description != null) {
            String trimmed = description.trim();
            description = trimmed.isEmpty() ? null : trimmed;
        }
    }

    public UpdateCardRequest(String title, String description) {
        this(title, description, null, null);
    }
}
