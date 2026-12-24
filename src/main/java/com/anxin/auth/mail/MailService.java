package com.anxin.auth.mail;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * 发送注册 / 重置密码邮件 OTP。
 */
@Service
public class MailService {

    private final JavaMailSender mailSender;

    /** @param mailSender SMTP 发送器 */
    public MailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * 发送注册邮箱验证码。
     *
     * @param toEmail 收件邮箱
     * @param code    6 位 OTP
     */
    public void sendRegisterOtp(String toEmail, String code) {
        sendOtp(toEmail, code, "注册验证码", "您的注册验证码是：");
    }

    /**
     * 发送密码重置邮箱验证码。
     *
     * @param toEmail 收件邮箱
     * @param code    6 位 OTP
     */
    public void sendPasswordResetOtp(String toEmail, String code) {
        sendOtp(toEmail, code, "密码重置验证码", "您的密码重置验证码是：");
    }

    /**
     * 通用 OTP 邮件发送。
     *
     * @param toEmail       收件邮箱
     * @param code          OTP
     * @param subjectSuffix 主题后缀
     * @param bodyPrefix    正文前缀
     */
    private void sendOtp(String toEmail, String code, String subjectSuffix, String bodyPrefix) {
        // 未配置邮件密码时直接失败，避免 silent no-op
        if (Config.MAIL_PASSWORD == null || Config.MAIL_PASSWORD.isEmpty()) {
            throw new ServiceException(503, "邮件服务未配置（缺少 JAI_MAIL_PASSWORD）");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(new InternetAddress(Config.MAIL_USER, Config.MAIL_FROM_NAME, "UTF-8"));
            helper.setTo(toEmail);
            helper.setSubject("【" + Config.MAIL_FROM_NAME + "】" + subjectSuffix);
            helper.setText(bodyPrefix + code + "\n\n"
                    + Config.AUTH_EMAIL_OTP_TTL_SECONDS / 60 + " 分钟内有效，请勿泄露给他人。\n"
                    + "如非本人操作，请忽略本邮件。", false);
            mailSender.send(message);
            // 日志脱敏邮箱
            LogUtils.info("[mail] {}已发送 to={}", subjectSuffix, maskEmail(toEmail));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            LogUtils.warn("[mail] 发送失败: {}", e.getMessage());
            throw new ServiceException(503, "验证码发送失败，请稍后重试");
        }
    }

    /**
     * 日志用邮箱脱敏。
     *
     * @param email 原始邮箱
     * @return 脱敏后字符串
     */
    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String domain = email.substring(at);
        if (name.length() <= 2) {
            return "***" + domain;
        }
        return name.substring(0, 2) + "***" + domain;
    }
}
