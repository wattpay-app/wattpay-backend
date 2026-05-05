package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.model.User;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromEmail;

    @Value("${app.mail.logo-url:https://asset.wattpay.com.ng/logo.png}")
    private String logoUrl;

    public void sendTestEmail(String to) {
        String html = buildTemplate(
                "Email Service Active",
                "WattPay email notification service is working correctly.",
                "Test Email",
                """
                <tr><td>Status</td><td><strong>Active ✅</strong></td></tr>
                """
        );

        sendHtml(to, "WattPay Email Service Test", html);
    }

    public void sendWalletCreditEmail(User user, BigDecimal amount, BigDecimal newBalance, String type) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "WattPay Credit Alert",
                "Your WattPay wallet has been credited successfully.",
                "Transaction Details",
                """
                <tr><td>Amount</td><td><strong>%s</strong></td></tr>
                <tr><td>New Balance</td><td><strong>%s</strong></td></tr>
                <tr><td>Transaction Type</td><td>%s</td></tr>
                """.formatted(
                        formatNaira(amount),
                        formatNaira(newBalance),
                        type != null ? type : "CREDIT"
                )
        );

        sendHtml(user.getEmail(), "Wallet Credited", html);
    }

    public void sendWalletDebitEmail(User user, BigDecimal amount, BigDecimal newBalance, String description) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "WattPay Debit Alert",
                "Your WattPay wallet has been debited successfully.",
                "Transaction Details",
                """
                <tr><td>Amount</td><td><strong>%s</strong></td></tr>
                <tr><td>New Balance</td><td><strong>%s</strong></td></tr>
                <tr><td>Description</td><td>%s</td></tr>
                """.formatted(
                        formatNaira(amount),
                        formatNaira(newBalance),
                        description != null ? description : "Wallet debit"
                )
        );

        sendHtml(user.getEmail(), "Wallet Debited", html);
    }

    public void sendPayoutSuccessEmail(User user, BigDecimal amount, String recipient) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "Transfer Successful",
                "Your transfer was completed successfully.",
                "Transfer Details",
                """
                <tr><td>Amount</td><td><strong>%s</strong></td></tr>
                <tr><td>Recipient</td><td>%s</td></tr>
                """.formatted(formatNaira(amount), recipient)
        );

        sendHtml(user.getEmail(), "Transfer Successful", html);
    }

    public void sendPayoutRefundEmail(User user, BigDecimal amount, BigDecimal newBalance) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "Transfer Failed",
                "Your transfer failed and the amount has been refunded to your wallet.",
                "Refund Details",
                """
                <tr><td>Refunded Amount</td><td><strong>%s</strong></td></tr>
                <tr><td>New Balance</td><td><strong>%s</strong></td></tr>
                """.formatted(formatNaira(amount), formatNaira(newBalance))
        );

        sendHtml(user.getEmail(), "Transfer Failed - Wallet Refunded", html);
    }

    public void sendPasswordResetEmail(User user, String otp) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "Password Reset Request",
                "We received a request to reset your WattPay password.",
                "Reset Details",
                """
                <tr>
                    <td>Reset Code</td>
                    <td>
                        <strong style="font-size:18px; letter-spacing:2px;">
                            %s
                        </strong>
                    </td>
                </tr>
                <tr>
                    <td>Expiry</td>
                    <td>10 minutes</td>
                </tr>
                """.formatted(otp)
        );

        sendHtml(user.getEmail(), "Reset Your WattPay Password", html);
    }

    private void sendHtml(String to, String subject, String html) {
        try {
            if (to == null || to.isBlank()) return;

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);

            mailSender.send(message);

            log.info("📧 HTML email sent | to={} subject={}", to, subject);

        } catch (Exception e) {
            log.error("❌ Failed to send HTML email | to={} subject={}", to, subject, e);
        }
    }

    private String buildTemplate(
            String title,
            String message,
            String tableTitle,
            String tableRows
    ) {
        return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
        </head>
        <body style="margin:0; padding:0; background:#f4f7fb; font-family:Arial, Helvetica, sans-serif; color:#1f2937;">
            <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f7fb; padding:30px 12px;">
                <tr>
                    <td align="center">
                        <table width="100%%" cellpadding="0" cellspacing="0" style="max-width:620px; background:#ffffff; border-radius:18px; overflow:hidden; box-shadow:0 10px 30px rgba(15,23,42,0.08);">
                            
                            <tr>
                                <td style="background:linear-gradient(135deg,#071b3a,#0b7cff); padding:32px 28px; text-align:center;">
                                    <img src="%s" alt="WattPay" style="max-width:150px; margin-bottom:20px;">
                                    <h1 style="margin:0; color:#ffffff; font-size:26px; font-weight:700;">%s</h1>
                                    <p style="margin:10px 0 0; color:#dbeafe; font-size:15px;">%s</p>
                                </td>
                            </tr>

                            <tr>
                                <td style="padding:32px 28px;">
                                    <p style="margin:0 0 22px; font-size:16px; line-height:1.6;">
                                        Hello Customer,
                                    </p>

                                    <div style="border:1px solid #e5e7eb; border-radius:14px; overflow:hidden;">
                                        <div style="background:#f9fafb; padding:16px 20px; border-bottom:1px solid #e5e7eb;">
                                            <strong style="font-size:15px; color:#111827;">%s</strong>
                                        </div>

                                        <table width="100%%" cellpadding="0" cellspacing="0" style="border-collapse:collapse;">
                                            %s
                                        </table>
                                    </div>

                                    <p style="margin:26px 0 0; font-size:14px; line-height:1.6; color:#6b7280;">
                                        If you did not authorize this transaction, please contact WattPay support immediately.
                                    </p>
                                </td>
                            </tr>

                            <tr>
                                <td style="background:#f9fafb; padding:22px 28px; text-align:center; border-top:1px solid #e5e7eb;">
                                    <p style="margin:0; font-size:13px; color:#6b7280;">
                                        Thank you for using WattPay.
                                    </p>
                                    <p style="margin:8px 0 0; font-size:12px; color:#9ca3af;">
                                        © WattPay. All rights reserved.
                                    </p>
                                </td>
                            </tr>

                        </table>
                    </td>
                </tr>
            </table>
        </body>
        </html>
        """.formatted(logoUrl, title, message, tableTitle, tableRows);
    }

    private boolean hasEmail(User user) {
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            log.warn("⚠ Email not sent. User has no email | userId={}", user.getId());
            return false;
        }
        return true;
    }

    private String formatNaira(BigDecimal amount) {
        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("en", "NG"));
        return formatter.format(amount);
    }

    
}