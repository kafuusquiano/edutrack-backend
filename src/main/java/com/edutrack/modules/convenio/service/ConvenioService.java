package com.edutrack.modules.convenio.service;
// Lógica de gestión de convenios y estados

import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.modules.convenio.dto.ConvenioDTO;
import com.edutrack.modules.convenio.dto.ConvenioRequestDTO;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.empresa.api.EmpresaApi;
import com.edutrack.modules.convenio.spi.UsoDeConvenios;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
public class ConvenioService {

    private final ConvenioRepository convenioRepository;
    private final EmpresaApi  empresaApi;
    private final ControlAcceso      controlAcceso;
    private final UsoDeConvenios solicitudApi;

    /** Coordinación: todos. Empresa y sus supervisores: los de la empresa. Estudiante: solo activos. */
    public List<ConvenioDTO> getAll() {
        Usuario u = controlAcceso.actual();
        List<Convenio> convenios = switch (u.getRol()) {
            case COORDINADOR, ADMIN_INSTITUCION -> convenioRepository.findAll();
            case EMPRESA, SUPERVISOR_EMPRESA -> u.getEmpresa() == null ? List.of()
                    : convenioRepository.findByEmpresaId(u.getEmpresa().getId());
            case ESTUDIANTE  -> convenioRepository.findByActivoTrue();
            case PLATAFORMA  -> List.of();
        };
        return convenios.stream().map(ConvenioDTO::de).toList();
    }

    public ConvenioDTO getById(Long id) {
        return ConvenioDTO.de(getVisible(id));
    }

    public List<ConvenioDTO> getByEmpresa(Long empresaId) {
        return convenioRepository.findByEmpresaId(empresaId).stream().map(ConvenioDTO::de).toList();
    }

    public List<ConvenioDTO> getPorVencer() {
        return convenioRepository.findConveniosPorVencer(
                LocalDate.now(),
                LocalDate.now().plusDays(30)
        ).stream().map(ConvenioDTO::de).toList();
    }

    public ConvenioDTO create(ConvenioRequestDTO dto) {
        validarFechas(dto);
        var empresa = empresaApi.findById(dto.getEmpresaId())
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
        Convenio convenio = Convenio.builder()
                .empresa(empresa)
                .descripcion(dto.getDescripcion())
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .estado(estadoPara(dto.getFechaFin()))
                .activo(true)
                .build();
        return ConvenioDTO.de(convenioRepository.save(convenio));
    }

    public ConvenioDTO update(Long id, ConvenioRequestDTO dto) {
        validarFechas(dto);
        Convenio convenio = getVisible(id);
        convenio.setDescripcion(dto.getDescripcion());
        convenio.setFechaInicio(dto.getFechaInicio());
        convenio.setFechaFin(dto.getFechaFin());
        convenio.setEstado(estadoPara(dto.getFechaFin()));
        return ConvenioDTO.de(convenioRepository.save(convenio));
    }

    /**
     * Renueva un convenio: alarga su fecha de fin y recalcula el estado (un convenio por vencer o vencido vuelve a
     * vigente). Queda activo. Así la empresa puede publicar ofertas y recibir prácticas que terminen más adelante.
     */
    public ConvenioDTO renovar(Long id, LocalDate nuevaFin) {
        Convenio convenio = getVisible(id);
        LocalDate hoy = LocalDate.now();
        if (!nuevaFin.isAfter(convenio.getFechaFin())) {
            throw new BadRequestException("La nueva fecha de fin debe ser posterior a la actual (" + convenio.getFechaFin() + ")");
        }
        if (!nuevaFin.isAfter(hoy)) throw new BadRequestException("La nueva fecha de fin debe ser posterior a hoy");
        if (nuevaFin.isAfter(hoy.plusYears(10))) throw new BadRequestException("Un convenio no puede renovarse por más de 10 años");
        convenio.setFechaFin(nuevaFin);
        convenio.setEstado(estadoPara(nuevaFin));
        convenio.setActivo(true);
        return ConvenioDTO.de(convenioRepository.save(convenio));
    }

    /** Mismo criterio que el aviso diario de vencimientos: vencido, por vencer (30 días) o vigente. */
    static EstadoConvenio estadoPara(LocalDate fechaFin) {
        LocalDate hoy = LocalDate.now();
        if (fechaFin.isBefore(hoy)) return EstadoConvenio.VENCIDO;
        if (fechaFin.isBefore(hoy.plusDays(30))) return EstadoConvenio.POR_VENCER;
        return EstadoConvenio.VIGENTE;
    }

    public void delete(Long id) {
        if (!convenioRepository.existsById(id))
            throw new ResourceNotFoundException("Convenio no encontrado");
        if (solicitudApi.existsByConvenioId(id)) {
            throw new BadRequestException("Este convenio tiene prácticas registradas: desactívalo en lugar de eliminarlo");
        }
        convenioRepository.deleteById(id);
    }

    public ConvenioDTO toggleActivo(Long id) {
        Convenio convenio = convenioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        convenio.setActivo(!convenio.getActivo());
        return ConvenioDTO.de(convenioRepository.save(convenio));
    }

    private Convenio getVisible(Long id) {
        Convenio convenio = convenioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        boolean visible = switch (controlAcceso.actual().getRol()) {
            case COORDINADOR, ADMIN_INSTITUCION -> true;
            case EMPRESA, SUPERVISOR_EMPRESA -> controlAcceso.esUsuarioDeEmpresa(convenio.getEmpresa());
            case ESTUDIANTE  -> Boolean.TRUE.equals(convenio.getActivo());
            case PLATAFORMA  -> false;
        };
        if (!visible) throw new UnauthorizedException("No tienes acceso a este convenio");
        return convenio;
    }

    private void validarFechas(ConvenioRequestDTO dto) {
        if (dto.getFechaFin().isBefore(dto.getFechaInicio())) {
            throw new BadRequestException("La fecha de fin no puede ser anterior a la fecha de inicio");
        }
    }
}
