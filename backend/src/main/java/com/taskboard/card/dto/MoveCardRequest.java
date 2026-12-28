package com.taskboard.card.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MoveCardRequest(
        @NotNull(message = "Cột đích không được để trống")
        Long targetListId,

        @NotNull(message = "Vị trí đích không được để trống")
        @Min(value = 0, message = "Vị trí đích phải lớn hơn hoặc bằng 0")
        Integer targetIndex
) {
}
