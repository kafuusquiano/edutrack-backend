package com.edutrack.modules.empresa.service;
// Lógica de negocio de empresas
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmpresaService {

    private final EmpresaRepository empresaRepository;

    public List<Empresa> getAll() {
        return empresaRepository.findByActivaTrue();
    }

    public Empresa getById(Long id) {
        return empresaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
    }

    public Empresa getByUsuarioId(Long usuarioId) {
        return empresaRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada para este usuario"));
    }

    public Empresa create(Empresa empresa) {
        if (empresa.getRuc() != null && empresaRepository.existsByRuc(empresa.getRuc())) {
            throw new BadRequestException("Ya existe una empresa con ese RUC");
        }
        // @Builder.Default no aplica al deserializar el JSON: sin esto "activa" llega null
        empresa.setActiva(true);
        return empresaRepository.save(empresa);
    }

    public Empresa update(Long id, Empresa datos) {
    Empresa empresa = getById(id);
    if (datos.getNombre()         != null) empresa.setNombre(datos.getNombre());
    if (datos.getSector()         != null) empresa.setSector(datos.getSector());
    if (datos.getDireccion()      != null) empresa.setDireccion(datos.getDireccion());
    if (datos.getTelefono()       != null) empresa.setTelefono(datos.getTelefono());
    if (datos.getContactoNombre() != null) empresa.setContactoNombre(datos.getContactoNombre());
    if (datos.getContactoEmail()  != null) empresa.setContactoEmail(datos.getContactoEmail());
    return empresaRepository.save(empresa);
}

    public void delete(Long id) {
        Empresa empresa = getById(id);
        empresa.setActiva(false);
        empresaRepository.save(empresa);
    }
}