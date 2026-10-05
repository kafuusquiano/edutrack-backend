package com.edutrack.modules.convenio.service;
// Lógica de gestión de convenios y estados

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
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

    public List<Convenio> getAll() {
    return convenioRepository.findAll(); 
    }

    public Convenio getById(Long id) {
        return convenioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
    }

    public List<Convenio> getByEmpresa(Long empresaId) {
        return convenioRepository.findByEmpresaId(empresaId);
    }

    public List<Convenio> getPorVencer() {
        return convenioRepository.findConveniosPorVencer(
                LocalDate.now(),
                LocalDate.now().plusDays(30)
        );
    }

    public Convenio create(Convenio convenio) {
        if (convenio.getFechaFin().isBefore(convenio.getFechaInicio())) {
            throw new BadRequestException("La fecha de fin no puede ser anterior a la fecha de inicio");
        }
        if (convenio.getEmpresa() == null || convenio.getEmpresa().getId() == null) {
            throw new BadRequestException("Debe especificar una empresa");
        }
        var empresa = empresaRepository.findById(convenio.getEmpresa().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
        convenio.setEmpresa(empresa);
        convenio.setEstado(EstadoConvenio.VIGENTE);
        // @Builder.Default no aplica al deserializar el JSON: sin esto "activo" llega null
        convenio.setActivo(true);
        return convenioRepository.save(convenio);
    }

    public Convenio update(Long id, Convenio datos) {
        Convenio convenio = getById(id);
        convenio.setDescripcion(datos.getDescripcion());
        convenio.setFechaInicio(datos.getFechaInicio());
        convenio.setFechaFin(datos.getFechaFin());
        return convenioRepository.save(convenio);
    }

    public void delete(Long id) {
    if (!convenioRepository.existsById(id))
        throw new ResourceNotFoundException("Convenio no encontrado");
    convenioRepository.deleteById(id);
}

    public Convenio toggleActivo(Long id) {
    Convenio convenio = convenioRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
    convenio.setActivo(!convenio.getActivo());
    return convenioRepository.save(convenio);
}
}