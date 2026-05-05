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
                row("Status", "<strong>Active ✅</strong>", false),
                "Customer"
        );

        sendHtml(to, "WattPay Email Service Test", html);
    }

    public void sendWalletCreditEmail(User user, BigDecimal amount, BigDecimal newBalance, String type) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "WattPay Credit Alert",
                "Your WattPay wallet has been credited successfully.",
                "Transaction Details",
                row("Amount", "<strong style=\"color:#059669;\">" + formatNaira(amount) + "</strong>", true) +
                row("New Balance", "<strong>" + formatNaira(newBalance) + "</strong>", true) +
                row("Transaction Type", type != null ? type : "CREDIT", false),
                getFirstName(user)
        );

        sendHtml(user.getEmail(), "Wallet Credited", html);
    }

    public void sendWalletDebitEmail(User user, BigDecimal amount, BigDecimal newBalance, String description) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "WattPay Debit Alert",
                "Your WattPay wallet has been debited successfully.",
                "Transaction Details",
                row("Amount", "<strong style=\"color:#dc2626;\">" + formatNaira(amount) + "</strong>", true) +
                row("New Balance", "<strong>" + formatNaira(newBalance) + "</strong>", true) +
                row("Description", description != null ? description : "Wallet debit", false),
                getFirstName(user)
        );

        sendHtml(user.getEmail(), "Wallet Debited", html);
    }

    public void sendPayoutSuccessEmail(User user, BigDecimal amount, String recipient) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "Transfer Successful",
                "Your transfer was completed successfully.",
                "Transfer Details",
                row("Amount", "<strong>" + formatNaira(amount) + "</strong>", true) +
                row("Recipient", recipient != null ? recipient : "Recipient", false),
                getFirstName(user)
        );

        sendHtml(user.getEmail(), "Transfer Successful", html);
    }

    public void sendPayoutRefundEmail(User user, BigDecimal amount, BigDecimal newBalance) {
        if (!hasEmail(user)) return;

        String html = buildTemplate(
                "Transfer Failed",
                "Your transfer failed and the amount has been refunded to your wallet.",
                "Refund Details",
                row("Refunded Amount", "<strong style=\"color:#059669;\">" + formatNaira(amount) + "</strong>", true) +
                row("New Balance", "<strong>" + formatNaira(newBalance) + "</strong>", false),
                getFirstName(user)
        );

        sendHtml(user.getEmail(), "Transfer Failed - Wallet Refunded", html);
    }

    public void sendPasswordResetEmail(User user, String otp) {
        if (!hasEmail(user)) return;

        String formattedOtp = formatOtp(otp);

        String html = buildTemplate(
                "Password Reset Request",
                "We received a request to reset your WattPay password. If you did not request this, please ignore this email.",
                "Reset Details",
                row(
                        "Reset Code",
                        "<strong style=\"font-size:22px; letter-spacing:4px; color:#0b7cff;\">" + formattedOtp + "</strong>",
                        true
                ) +
                row("Expiry", "10 minutes", false),
                getFirstName(user)
        );

        sendHtml(user.getEmail(), "Reset Your WattPay Password", html);
    }

    private String row(String label, String value, boolean borderBottom) {
        String border = borderBottom ? "border-bottom:1px solid #f1f5f9;" : "";

        return """
        <tr>
            <td style="padding:16px 22px; %s color:#6b7280; font-size:14px; line-height:1.5; vertical-align:middle;">
                %s
            </td>
            <td style="padding:16px 22px; %s text-align:right; color:#111827; font-size:14px; line-height:1.5; vertical-align:middle;">
                %s
            </td>
        </tr>
        """.formatted(border, safe(label), border, value != null ? value : "");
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
            String tableRows,
            String customerName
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
                                    <p style="margin:10px 0 0; color:#dbeafe; font-size:15px; line-height:1.5;">%s</p>
                                </td>
                            </tr>

                            <tr>
                                <td style="padding:32px 28px;">
                                    <p style="margin:0 0 22px; font-size:16px; line-height:1.6;">
                                        Hello %s,
                                    </p>

                                    <div style="border:1px solid #e5e7eb; border-radius:14px; overflow:hidden;">
                                        <div style="background:#f9fafb; padding:18px 22px; border-bottom:1px solid #e5e7eb;">
                                            <strong style="font-size:15px; color:#111827;">%s</strong>
                                        </div>

                                        <table width="100%%" cellpadding="0" cellspacing="0" style="border-collapse:separate; border-spacing:0;">
                                            %s
                                        </table>
                                    </div>

                                    <p style="margin:26px 0 0; font-size:14px; line-height:1.6; color:#6b7280;">
                                        For your security, please do not share your WattPay account details, password, PIN, or OTP with anyone.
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
        """.formatted(
                logoUrl,
                safe(title),
                safe(message),
                safe(customerName),
                safe(tableTitle),
                tableRows
        );
    }

    private boolean hasEmail(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            log.warn("⚠ Email not sent. User has no email");
            return false;
        }
        return true;
    }

    private String getFirstName(User user) {
        if (user == null || user.getFullName() == null || user.getFullName().isBlank()) {
            return "Customer";
        }

        String firstName = user.getFullName().trim().split("\\s+")[0];

        if (firstName.isBlank()) {
            return "Customer";
        }

        return capitalize(firstName);
    }

    private String capitalize(String value) {
        if (value == null || value.isBlank()) {
            return "Customer";
        }

        String clean = value.trim();

        if (clean.length() == 1) {
            return clean.toUpperCase();
        }

        return clean.substring(0, 1).toUpperCase() + clean.substring(1).toLowerCase();
    }

    private String formatNaira(BigDecimal amount) {
        if (amount == null) {
            amount = BigDecimal.ZERO;
        }

        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("en", "NG"));
        return formatter.format(amount);
    }

    private String formatOtp(String otp) {
        if (otp == null) return "";

        String digitsOnly = otp.replaceAll("\\D", "");

        if (digitsOnly.length() <= 3) {
            return digitsOnly;
        }

        return digitsOnly.substring(0, 3) + "-" + digitsOnly.substring(3);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}