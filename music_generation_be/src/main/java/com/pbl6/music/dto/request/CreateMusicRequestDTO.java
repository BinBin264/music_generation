package com.pbl6.music.dto.request;

import jakarta.validation.constraints.NotNull;

public record CreateMusicRequestDTO(String composerUserName, @NotNull Long categoryId) {
}
