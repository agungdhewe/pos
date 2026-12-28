package pos.admin.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String mailFrom;
    private final String publicBaseUrl;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@pos-admin.local}") String mailFrom,
            @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.mailFrom = mailFrom != null && !mailFrom.isBlank() ? mailFrom.trim() : "no-reply@pos-admin.local";
        String base = publicBaseUrl != null ? publicBaseUrl.trim() : "http://localhost:8080";
        this.publicBaseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public void sendInvitationEmail(
            String toEmail,
            String roleName,
            String partnerName,
            String rawToken,
            int ttlHours
    ) {
        String link = publicBaseUrl + "/onboarding.html?token=" + rawToken;
        String partnerLineText = (partnerName != null && !partnerName.isBlank())
                ? "Partner: " + partnerName + "\n"
                : "";
        String partnerLineHtml = (partnerName != null && !partnerName.isBlank())
                ? "<p style=\"margin:0 0 8px 0;\"><strong>Partner:</strong> " + escapeHtml(partnerName) + "</p>"
                : "";

        String subject = "Undangan Aktivasi Akun POS Admin";
        String plainText = "Halo,\n\n"
                + "Anda diundang untuk mengaktifkan akun pada sistem POS.\n"
                + "Role: " + roleName + "\n"
                + partnerLineText
                + "\nSilakan buka tautan berikut untuk melengkapi data akun Anda:\n"
                + link + "\n\n"
                + "Jika tombol tidak berfungsi pada email HTML, salin dan tempel URL di atas ke browser Anda.\n"
                + "Tautan ini berlaku selama " + ttlHours + " jam.\n";

        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#1f2937;line-height:1.5;">
                  <h2 style="margin:0 0 12px 0;color:#111827;">Undangan Aktivasi Akun POS</h2>
                  <p style="margin:0 0 12px 0;">Anda telah diundang untuk bergabung dengan sistem POS dengan detail berikut:</p>
                  <div style="background:#f3f4f6;border-radius:8px;padding:12px 16px;margin:0 0 16px 0;">
                    <p style="margin:0 0 4px 0;"><strong>Role:</strong> %s</p>
                    %s
                  </div>
                  <p style="margin:0 0 16px 0;">
                    <a href="%s" style="display:inline-block;background:#2563eb;color:#ffffff;text-decoration:none;padding:10px 18px;border-radius:6px;font-weight:600;">
                      Aktifkan Akun Sekarang
                    </a>
                  </p>
                  <p style="margin:0 0 6px 0;font-size:13px;color:#4b5563;">Jika tombol di atas tidak berfungsi, salin dan tempel URL berikut ke browser Anda:</p>
                  <p style="margin:0 0 16px 0;font-size:12px;word-break:break-all;background:#f9fafb;border:1px solid #e5e7eb;padding:8px 10px;border-radius:4px;">%s</p>
                  <p style="margin:0;font-size:12px;color:#6b7280;">Tautan ini berlaku selama %d jam.</p>
                </div>
                """.formatted(escapeHtml(roleName), partnerLineHtml, escapeHtml(link), escapeHtml(link), ttlHours);

        sendHtmlAndText(toEmail, subject, plainText, html);
    }

    public void sendPasswordResetEmail(String toEmail, String username, String rawToken, int ttlMinutes) {
        String link = publicBaseUrl + "/reset-password.html?token=" + rawToken;
        String subject = "Reset Password Akun POS Admin";
        String plainText = "Halo " + username + ",\n\n"
                + "Kami menerima permintaan untuk mereset password akun POS Anda.\n"
                + "Silakan buka tautan berikut untuk membuat password baru:\n"
                + link + "\n\n"
                + "Jika tombol tidak berfungsi pada email HTML, salin dan tempel URL di atas ke browser Anda.\n"
                + "Tautan ini berlaku selama " + ttlMinutes + " menit dan hanya dapat digunakan satu kali.\n"
                + "Jika Anda tidak merasa meminta reset password, abaikan email ini.\n";

        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#1f2937;line-height:1.5;">
                  <h2 style="margin:0 0 12px 0;color:#111827;">Reset Password POS Admin</h2>
                  <p style="margin:0 0 12px 0;">Halo <strong>%s</strong>, kami menerima permintaan untuk mereset password akun Anda.</p>
                  <p style="margin:0 0 16px 0;">
                    <a href="%s" style="display:inline-block;background:#2563eb;color:#ffffff;text-decoration:none;padding:10px 18px;border-radius:6px;font-weight:600;">
                      Reset Password
                    </a>
                  </p>
                  <p style="margin:0 0 6px 0;font-size:13px;color:#4b5563;">Jika tombol di atas tidak berfungsi, salin dan tempel URL berikut ke browser Anda:</p>
                  <p style="margin:0 0 16px 0;font-size:12px;word-break:break-all;background:#f9fafb;border:1px solid #e5e7eb;padding:8px 10px;border-radius:4px;">%s</p>
                  <p style="margin:0;font-size:12px;color:#6b7280;">Tautan ini berlaku selama %d menit dan hanya dapat digunakan satu kali. Abaikan email ini jika Anda tidak meminta reset password.</p>
                </div>
                """.formatted(escapeHtml(username), escapeHtml(link), escapeHtml(link), ttlMinutes);

        sendHtmlAndText(toEmail, subject, plainText, html);
    }

    public void sendPasswordChangedEmail(String toEmail, String username, String fullName, String changedAtText) {
        String displayName = (fullName != null && !fullName.isBlank()) ? fullName : username;
        String subject = "Notifikasi Perubahan Password Akun POS Admin";
        String plainText = "Halo " + displayName + ",\n\n"
                + "Password akun POS Admin Anda (" + username + ") telah berhasil diubah pada " + changedAtText + ".\n\n"
                + "Jika Anda tidak merasa melakukan perubahan ini, segera hubungi Administrator.\n";

        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#1f2937;line-height:1.5;">
                  <h2 style="margin:0 0 12px 0;color:#111827;">Password Akun Telah Diubah</h2>
                  <p style="margin:0 0 12px 0;">Halo <strong>%s</strong>,</p>
                  <p style="margin:0 0 12px 0;">Password untuk akun <code>%s</code> telah berhasil diubah pada <strong>%s</strong>.</p>
                  <p style="margin:0;font-size:13px;color:#4b5563;">Jika Anda tidak merasa melakukan perubahan ini, segera hubungi Administrator sistem.</p>
                </div>
                """.formatted(escapeHtml(displayName), escapeHtml(username), escapeHtml(changedAtText));

        sendHtmlAndText(toEmail, subject, plainText, html);
    }

    private void sendHtmlAndText(String toEmail, String subject, String plainText, String html) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null || mailHost.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Server SMTP email belum dikonfigurasi. Atur SPRING_MAIL_HOST terlebih dahulu."
            );
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            sender.send(message);
        } catch (MessagingException | RuntimeException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gagal mengirim email ke " + toEmail + ". Periksa konfigurasi SMTP."
            );
        }
    }

    private static String escapeHtml(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
