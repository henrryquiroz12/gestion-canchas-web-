package com.canchas.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordResetDTO {
    @NotBlank
    private String token;

    @NotBlank(message = "Ingresa una nueva contraseña.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    private String password;

    @NotBlank(message = "Confirma tu nueva contraseña.")
    private String confirmPassword;
}
