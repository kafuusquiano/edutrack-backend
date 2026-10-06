package com.edutrack.modules.curriculum.controller;
// Endpoints del CV del estudiante y del directorio de talento
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.curriculum.dto.CurriculumDTO;
import com.edutrack.modules.curriculum.dto.TalentoDTO;
import com.edutrack.modules.curriculum.service.CurriculumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cv")
@RequiredArgsConstructor
public class CurriculumController {

    private final CurriculumService curriculumService;

    @PreAuthorize("hasAuthority('CV_GESTIONAR')")
    @GetMapping("/mio")
    public ResponseEntity<ApiResponse<CurriculumDTO>> miCv() {
        return ResponseEntity.ok(ApiResponse.ok(curriculumService.miCv()));
    }

    @PreAuthorize("hasAuthority('CV_GESTIONAR')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CurriculumDTO>> subir(@RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(ApiResponse.ok("CV guardado", curriculumService.subir(archivo)));
    }

    @PreAuthorize("hasAuthority('CV_GESTIONAR')")
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> delete() {
        curriculumService.eliminar();
        return ResponseEntity.ok(ApiResponse.ok("CV eliminado", null));
    }

    @PreAuthorize("hasAuthority('CV_GESTIONAR')")
    @PatchMapping("/visibilidad")
    public ResponseEntity<ApiResponse<CurriculumDTO>> updateVisibilidad(@RequestBody Map<String, Boolean> body) {
        boolean visible = Boolean.TRUE.equals(body.get("visible"));
        return ResponseEntity.ok(ApiResponse.ok(
                visible ? "Tu CV es visible para las empresas" : "Tu CV ya no es visible en Talento",
                curriculumService.cambiarVisibilidad(visible)));
    }

    // El acceso (estudiante, coordinación, empresa a la que postuló o CV visible) lo decide el service
    @GetMapping("/estudiante/{estudianteId}/archivo")
    public ResponseEntity<byte[]> descargar(@PathVariable Long estudianteId) {
        return curriculumService.descargar(estudianteId).respuesta();
    }

    @PreAuthorize("hasAuthority('TALENTO_VER')")
    @GetMapping("/talento")
    public ResponseEntity<ApiResponse<List<TalentoDTO>>> talento() {
        return ResponseEntity.ok(ApiResponse.ok(curriculumService.talento()));
    }
}
