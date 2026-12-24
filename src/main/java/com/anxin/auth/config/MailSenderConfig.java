package com.anxin.auth.config;

import com.anxin.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

/**
 * 邮件发送（注册 OTP）。密码仅来自 {@link Config#MAIL_PASSWORD} / 环境变量。
 */
@Configuration
public class MailSenderConfig {

    /**
     * 按 {@link Config} 组装 SMTP JavaMailSender。
     *
     * @return 邮件发送器
     */
    @Bean
    public JavaMailSender javaMailSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(Config.MAIL_HOST);
        sender.setPort(Config.MAIL_PORT);
        sender.setUsername(Config.MAIL_USER);
        // 密码来自环境变量，禁止硬编码
        sender.setPassword(Config.MAIL_PASSWORD != null ? Config.MAIL_PASSWORD : "");
        sender.setDefaultEncoding("UTF-8");

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", String.valueOf(Config.MAIL_SSL_ENABLE));
        props.put("mail.smtp.starttls.enable", String.valueOf(Config.MAIL_STARTTLS_ENABLE));
        props.put("mail.smtp.socketFactory.port", String.valueOf(Config.MAIL_PORT));
        props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }
}
