package com.edutrack.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Map;
import java.util.Properties;

/**
 * Cliente SMTP. Las opciones de JavaMail salen de spring.mail.properties.* (application.properties y perfiles),
 * así cambiar de proveedor no exige tocar código. Antes estaban fijas aquí: se ignoraba la configuración,
 * ssl.trust apuntaba siempre a smtp.gmail.com y mail.debug=true volcaba al log la conversación SMTP completa,
 * incluida la autenticación (contraseña en base64).
 */
@Slf4j
@Configuration
public class MailConfig {

    @Value("${spring.mail.host}")
    private String host;

    @Value("${spring.mail.port}")
    private int port;

    @Value("${spring.mail.username}")
    private String username;

    @Value("${spring.mail.password}")
    private String password;

    /** Traza SMTP de JavaMail: solo para diagnosticar en local (MAIL_DEBUG=true); muestra credenciales */
    @Value("${app.mail.debug:false}")
    private boolean debug;

    @Bean
    public JavaMailSender javaMailSender(Environment env) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(host);
        mailSender.setPort(port);
        mailSender.setUsername(username);
        mailSender.setPassword(password);

        // Nombre ASCII en el saludo SMTP: el nombre del equipo puede tener tildes ("Kafú Usquiano")
        System.setProperty("mail.smtp.localhost", "localhost");

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.localhost", "localhost");
        Map<String, String> configuradas = Binder.get(env)
                .bind("spring.mail.properties", Bindable.mapOf(String.class, String.class))
                .orElse(Map.of());
        props.putAll(configuradas);
        props.put("mail.debug", String.valueOf(debug));
        log.info("Correo: {}:{} · STARTTLS {} · auth {}", host, port,
                props.getProperty("mail.smtp.starttls.enable"), props.getProperty("mail.smtp.auth"));
        return mailSender;
    }
}
