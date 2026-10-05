package com.edutrack.modules.convenio.service;
// Lógica de gestión de convenios y estados

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.convenio.dto.ConvenioDTO;
import com.edutrack.modules.convenio.dto.ConvenioRequestDTO;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConvenioService {

    private final ConvenioRepository convenioRepository;
    private final EmpresaRepository  empresaRepository;
    private final ControlAcceso      controlAcceso;

    /** Coordinador: todos. Empresa: los suyos. Estudiante: solo activos (para elegir al postular). */
    public List<ConvenioDTO> getAll() {
        Usuario u = controlAcceso.actual();
        List<Convenio> convenios = switch (u.getRol()) {
            case COORDINADOR -> convenioRepository.findAll();
            case EMPRESA     -> empresaRepository.findByUsuarioId(u.getId())
                    .map(e -> convenioRepository.findByEmpresaId(e.getId()))
                    .orElse(List.of());
            case ESTUDIANTE  -> convenioRepository.findByActivoTrue();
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
        var empresa = empresaRepository.findById(dto.getEmpresaId())
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
        Convenio convenio = Convenio.builder()
                .empresa(empresa)
                .descripcion(dto.getDescripcion())
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .estado(EstadoConvenio.VIGENTE)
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
        return ConvenioDTO.de(convenioRepository.save(convenio));
    }

    public void delete(Long id) {
        if (!convenioRepository.existsById(id))
            throw new ResourceNotFoundException("Convenio no encontrado");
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
            case COORDINADOR -> true;
            case EMPRESA     -> controlAcceso.esUsuarioDeEmpresa(convenio.getEmpresa());
            case ESTUDIANTE  -> Boolean.TRUE.equals(convenio.getActivo());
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
