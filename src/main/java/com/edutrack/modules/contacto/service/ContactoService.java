package com.edutrack.modules.contacto.service;
// Formulario de contacto público: guarda el mensaje y avisa por correo al buzón de la plataforma
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.contacto.dto.ContactoRequestDTO;
import com.edutrack.modules.contacto.entity.MensajeContacto;
import com.edutrack.modules.contacto.repository.MensajeContactoRepository;
import com.edutrack.security.LimitadorIntentos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ContactoService {

    // Deben coincidir con las opciones del formulario (ContactoPage.jsx)
    private static final Set<String> ASUNTOS = Set.of(
            "Consulta general", "Soporte técnico", "Acceso a la plataforma", "Convenios institucionales", "Otro");

    private static final int POR_IP_POR_HORA = 5;
    // Tope total: aunque se falsee la IP, el formulario nunca sirve para enviar correos masivos
    private static final int GLOBAL_POR_HORA = 50;

    private final MensajeContactoRepository repository;
    private final EmailService              emailService;
    private final LimitadorIntentos         limitador;

    @Value("${app.contacto.email}")
    private String buzonContacto;

    public void recibir(ContactoRequestDTO dto, String ip) {
        // Bot detectado por el campo trampa: se responde como si nada para no darle pistas
        if (dto.getWebsite() != null && !dto.getWebsite().isBlank()) {
            log.info("Mensaje de contacto descartado (honeypot) desde {}", ip);
            return;
        }
        if (!ASUNTOS.contains(dto.getAsunto())) {
            throw new BadRequestException("Asunto no válido");
        }
        limitador.verificar("contacto:" + ip, POR_IP_POR_HORA, Duration.ofHours(1),
                "Enviaste demasiados mensajes. Inténtalo de nuevo en una hora.");
        limitador.verificar("contacto:global", GLOBAL_POR_HORA, Duration.ofHours(1),
                "El formulario recibe demasiados mensajes en este momento. Inténtalo más tarde.");

        LocalDateTime ahora = LocalDateTime.now();
        MensajeContacto mensaje = repository.save(MensajeContacto.builder()
                .nombre(dto.getNombre().trim())
                .email(dto.getEmail().trim())
                .asunto(dto.getAsunto())
                .mensaje(dto.getMensaje().trim())
                .ip(ip)
                .aceptoPrivacidadEn(ahora)
                .creadoEn(ahora)
                .build());

        // El mensaje queda guardado aunque falle el correo: no se pierde
        try {
            emailService.enviarMensajeContacto(buzonContacto, mensaje.getNombre(), mensaje.getEmail(),
                    mensaje.getAsunto(), mensaje.getMensaje());
        } catch (Exception e) {
            log.warn("Mensaje de contacto {} guardado, pero no se pudo avisar por correo: {}", mensaje.getId(), e.getMessage());
        }
    }
}
