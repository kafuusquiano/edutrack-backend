package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.dto.AsistenteConfigDTO;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.asistente.repository.AsistenteConfigRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AsistenteConfigService {

    private final AsistenteConfigRepository configRepository;
    private final UsuarioRepository         usuarioRepository;

    @Transactional
    public AsistenteConfig getOrCreate(String email) {
        return configRepository.findByUsuarioEmail(email)
                .orElseGet(() -> {
                    var usuario = usuarioRepository.findByEmail(email)
                            .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
                    return configRepository.save(
                        AsistenteConfig.builder().usuario(usuario).build()
                    );
                });
    }

    public AsistenteConfigDTO getOrCreateDTO(String email) {
        return toDTO(getOrCreate(email));
    }

    @Transactional
    public AsistenteConfigDTO updateDTO(String email, AsistenteConfigDTO body) {
        AsistenteConfig config = getOrCreate(email);
        config.setPuedeVerSolicitudes(body.getPuedeVerSolicitudes());
        config.setPuedeVerHoras(body.getPuedeVerHoras());
        config.setPuedeVerDocumentos(body.getPuedeVerDocumentos());
        config.setPuedeVerUsuarios(body.getPuedeVerUsuarios());
        config.setPuedeCrearRegistros(body.getPuedeCrearRegistros());
        config.setPuedeCambiarEstados(body.getPuedeCambiarEstados());
        config.setPuedeEliminar(body.getPuedeEliminar());
        return toDTO(configRepository.save(config));
    }

    private AsistenteConfigDTO toDTO(AsistenteConfig c) {
        AsistenteConfigDTO dto = new AsistenteConfigDTO();
        dto.setPuedeVerSolicitudes(c.getPuedeVerSolicitudes());
        dto.setPuedeVerHoras(c.getPuedeVerHoras());
        dto.setPuedeVerDocumentos(c.getPuedeVerDocumentos());
        dto.setPuedeVerUsuarios(c.getPuedeVerUsuarios());
        dto.setPuedeCrearRegistros(c.getPuedeCrearRegistros());
        dto.setPuedeCambiarEstados(c.getPuedeCambiarEstados());
        dto.setPuedeEliminar(c.getPuedeEliminar());
        return dto;
    }
}