package com.edutrack.modules.contacto.repository;
// Consultas JPA de mensajes de contacto
import com.edutrack.modules.contacto.entity.MensajeContacto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeContactoRepository extends JpaRepository<MensajeContacto, Long> {
}
