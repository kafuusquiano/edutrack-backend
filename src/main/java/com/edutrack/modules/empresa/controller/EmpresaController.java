package com.edutrack.modules.empresa.controller;
// Endpoints CRUD de empresas

import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.service.EmpresaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/empresas")
@RequiredArgsConstructor
public class EmpresaController {

    private final EmpresaService empresaService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Empresa>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getAll()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Empresa>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Empresa>> create(@RequestBody Empresa empresa) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Empresa registrada", empresaService.create(empresa)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Empresa>> update(
            @PathVariable Long id,
            @RequestBody Empresa datos) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Empresa actualizada", empresaService.update(id, datos)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        empresaService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Empresa eliminada", null));
    }
}