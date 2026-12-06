package com.canchas.web.service;

import com.canchas.web.config.PasswordResetProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class PasswordResetEmailSender {
    private final JavaMailSender mailSender;
    private final PasswordResetProperties properties;

    @Value("${fqs.mail.from}")
    private String from;

    public void send(String recipient, String fullName, String rawToken) {
        String baseUrl = properties.getBaseUrl().replaceAll("/+$", "");
        String link = baseUrl + "/restablecer-contrasena?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        long minutes = properties.getTokenLifetime().toMinutes();
        String greetingName = fullName == null || fullName.isBlank() ? "" : " " + fullName.trim();
        String escapedName = escapeHtml(greetingName);
        String escapedLink = escapeHtml(link);

        String plainText = "Hola" + greetingName + ",\n\n"
                + "Recibimos una solicitud para restablecer la contraseña de tu cuenta. "
                + "El enlace es válido durante " + minutes + " minutos:\n\n"
                + link + "\n\n"
                + "El enlace se puede usar una sola vez. Si no solicitaste este cambio, ignora este mensaje.\n\n"
                + "Fredy Queen Soccer";
        String html = """
                <!doctype html>
                <html lang="es">
                <body style="margin:0;padding:0;background-color:#f1f5f3;font-family:Arial,Helvetica,sans-serif;color:#1e293b;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background-color:#f1f5f3;padding:32px 12px;">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:560px;background:#ffffff;border:1px solid #dce8e2;border-radius:16px;overflow:hidden;">
                        <tr><td style="background:#0b1e16;padding:24px 32px;text-align:center;">
                          <div style="font-size:13px;letter-spacing:2px;text-transform:uppercase;color:#a7f3d0;">Fredy Queen Soccer</div>
                          <div style="font-size:22px;font-weight:bold;color:#ffffff;margin-top:8px;">Recupera el acceso a tu cuenta</div>
                        </td></tr>
                        <tr><td style="padding:32px;">
                          <p style="font-size:16px;line-height:1.6;margin:0 0 16px;">Hola%s,</p>
                          <p style="font-size:15px;line-height:1.7;color:#475569;margin:0 0 24px;">Recibimos una solicitud para cambiar la contraseña de tu cuenta. Usa el botón para elegir una nueva:</p>
                          <div style="text-align:center;margin:28px 0;">
                            <a href="%s" style="display:inline-block;background:#10b981;color:#ffffff;text-decoration:none;font-size:16px;font-weight:bold;padding:14px 26px;border-radius:10px;">Restablecer contraseña</a>
                          </div>
                          <p style="font-size:14px;line-height:1.6;color:#475569;margin:0 0 10px;">Este enlace vence en <strong>%d minutos</strong> y solo se puede usar una vez.</p>
                          <p style="font-size:13px;line-height:1.6;color:#64748b;margin:0 0 8px;">Si el botón no funciona, copia este enlace en tu navegador:</p>
                          <p style="font-size:12px;line-height:1.6;word-break:break-all;margin:0 0 24px;"><a href="%s" style="color:#047857;">%s</a></p>
                          <div style="border-top:1px solid #e2e8f0;padding-top:18px;">
                            <p style="font-size:13px;line-height:1.6;color:#64748b;margin:0;">Si no solicitaste este cambio, puedes ignorar este mensaje. Tu contraseña actual seguirá igual.</p>
                          </div>
                        </td></tr>
                        <tr><td style="background:#f8faf9;padding:16px 24px;text-align:center;color:#64748b;font-size:12px;">Fredy Queen Soccer · Trujillo, Perú</td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(escapedName, escapedLink, minutes, escapedLink, escapedLink);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(recipient);
            helper.setSubject("Restablece tu contraseña - Fredy Queen Soccer");
            helper.setText(plainText, html);
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new MailException("No fue posible preparar el correo de recuperación") { };
        }
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
