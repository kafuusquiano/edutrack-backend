package com.edutrack.modules.documento.controller;
// Endpoints para subir y listar documentos
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.documento.dto.DocumentoDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.service.DocumentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/documentos")
@RequiredArgsConstructor
public class DocumentoController {

    private final DocumentoService documentoService;

    @GetMapping("/solicitud/{solicitudId}")
    public ResponseEntity<ApiResponse<List<DocumentoDTO>>> getBySolicitud(
            @PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(
                documentoService.getBySolicitud(solicitudId)));
    }

    // Contenido del documento (privado): solo para quien puede ver la solicitud
    @GetMapping("/{id}/archivo")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        return documentoService.descargar(id).respuesta();
    }

    @PreAuthorize("hasAuthority('DOCUMENTO_SUBIR')")
    @PostMapping(value = "/subir", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentoDTO>> subir(
            @RequestParam("archivo")     MultipartFile archivo,
            @RequestParam("solicitudId") Long solicitudId,
            @RequestParam("tipo")        String tipo) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Documento subido correctamente",
                documentoService.subirDocumento(archivo, solicitudId, tipo)));
    }

    @PreAuthorize("hasAuthority('DOCUMENTO_SUBIR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Long id) {
        documentoService.eliminarDocumento(id);
        return ResponseEntity.ok(ApiResponse.ok("Documento eliminado", null));
    }
}