package com.canchas.web.controller;

import com.canchas.web.config.PasswordResetRateLimiter;
import com.canchas.web.dto.PasswordResetDTO;
import com.canchas.web.dto.PasswordResetRequestDTO;
import com.canchas.web.service.PasswordResetService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class PasswordResetController {
    private static final String GENERIC_RESPONSE = "Si el correo corresponde a una cuenta activa, recibirás instrucciones para restablecer tu contraseña.";

    private final PasswordResetService passwordResetService;
    private final PasswordResetRateLimiter rateLimiter;

    @GetMapping("/recuperar-contrasena")
    public String showRequestForm(Model model) {
        if (!model.containsAttribute("requestDto")) model.addAttribute("requestDto", new PasswordResetRequestDTO());
        return "auth/password-reset-request";
    }

    @PostMapping("/recuperar-contrasena")
    public String requestReset(@Valid @ModelAttribute("requestDto") PasswordResetRequestDTO dto,
                               BindingResult result,
                               jakarta.servlet.http.HttpServletRequest request,
                               RedirectAttributes redirectAttributes,
                               Model model) {
        if (result.hasErrors()) return "auth/password-reset-request";

        if (rateLimiter.allow(request.getRemoteAddr())) {
            passwordResetService.requestReset(dto.getEmail());
        }
        redirectAttributes.addFlashAttribute("resetMessage", GENERIC_RESPONSE);
        return "redirect:/recuperar-contrasena?enviado";
    }

    @GetMapping("/restablecer-contrasena")
    public String showResetForm(@RequestParam(required = false) String token,
                                Model model,
                                HttpServletResponse response) {
        preventCachingAndReferrerLeak(response);
        if (!passwordResetService.isTokenUsable(token)) return "auth/password-reset-invalid";
        PasswordResetDTO dto = new PasswordResetDTO();
        dto.setToken(token);
        model.addAttribute("resetDto", dto);
        return "auth/password-reset-form";
    }

    @PostMapping("/restablecer-contrasena")
    public String resetPassword(@Valid @ModelAttribute("resetDto") PasswordResetDTO dto,
                                BindingResult result,
                                Model model,
                                HttpServletResponse response) {
        preventCachingAndReferrerLeak(response);
        if (!passwordResetService.isTokenUsable(dto.getToken())) return "auth/password-reset-invalid";
        if (dto.getPassword() != null && !dto.getPassword().equals(dto.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "password.mismatch", "Las contraseñas no coinciden.");
        }
        if (dto.getPassword() != null && dto.getPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            result.rejectValue("password", "password.tooLong", "La contraseña no puede superar 72 bytes UTF-8.");
        }
        if (result.hasErrors()) return "auth/password-reset-form";
        if (!passwordResetService.resetPassword(dto.getToken(), dto.getPassword())) {
            return "auth/password-reset-invalid";
        }
        return "redirect:/login?passwordReset=true";
    }

    private static void preventCachingAndReferrerLeak(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Referrer-Policy", "no-referrer");
    }
}
