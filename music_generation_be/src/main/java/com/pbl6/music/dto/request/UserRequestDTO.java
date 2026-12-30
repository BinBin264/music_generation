package com.pbl6.music.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserRequestDTO {

    /** Rules that apply only when the user is created. */
    public interface OnCreate {
    }

    @NotBlank
    @Size(max = 255)
    private String userNameRequestDTO;

    @NotBlank
    @Size(max = 255)
    private String fullNameRequestDTO;

    @NotBlank
    @Email
    @Size(max = 255)
    private String emailRequestDTO;

    /** Ignored on update. */
    @NotBlank(groups = OnCreate.class)
    private String passwordRequestDTO;

    @NotNull
    @Size(max = 255)
    private String phoneNumberRequestDTO;
}
