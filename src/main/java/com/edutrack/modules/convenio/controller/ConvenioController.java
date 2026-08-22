package com.edutrack.modules.convenio.controller;
// Endpoints CRUD de convenios universidad-empresa
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/convenios")
@RequiredArgsConstructor
public class ConvenioController {

    private final ConvenioRepository convenioRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Convenio>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(convenioRepository.findAll()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Convenio>> getById(@PathVariable Long id) {
        Convenio c = convenioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        return ResponseEntity.ok(ApiResponse.ok(c));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Convenio>> create(@RequestBody Convenio convenio) {
        return ResponseEntity.ok(ApiResponse.ok("Convenio creado", convenioRepository.save(convenio)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        convenioRepository.deleteById(id);
        return ResponseEntity.ok(ApiResponse.ok("Convenio eliminado", null));
    }

    @GetMapping("/por-vencer")
    public ResponseEntity<ApiResponse<List<Convenio>>> porVencer() {
        LocalDate hoy    = LocalDate.now();
        LocalDate limite = hoy.plusDays(30);
        return ResponseEntity.ok(ApiResponse.ok(convenioRepository.findConveniosPorVencer(hoy, limite)));
    }
}