package com.edutrack.config;
// JavaMailSender para notificaciones SMTP
import org.springframework.context.annotation.Configuration;

// La configuración de mail se maneja automáticamente por Spring Boot
// a través de las propiedades spring.mail.* en application-dev.yml
// Este archivo existe para documentar que el Bean JavaMailSender
// es provisto por spring-boot-starter-mail
@Configuration
public class MailConfig {
}