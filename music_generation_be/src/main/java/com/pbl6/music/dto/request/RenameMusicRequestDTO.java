package com.pbl6.music.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameMusicRequestDTO(@NotBlank @Size(max = 255) String title) {
}
