package com.edutrack.modules.comunicacion.controller;
// Chat por práctica (los permisos por canal los verifica ReglasConversacion en el service)
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.comunicacion.dto.ConversacionDTO;
import com.edutrack.modules.comunicacion.dto.EstadoDocumentosDTO;
import com.edutrack.modules.comunicacion.dto.MensajeDTO;
import com.edutrack.modules.comunicacion.dto.SolicitarDocumentoRequest;
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.comunicacion.service.ConversacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/conversaciones")
@RequiredArgsConstructor
public class ConversacionController {

    private final ConversacionService conversacionService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ConversacionDTO>>> listar() {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.listar()));
    }

    @GetMapping("/no-leidos")
    public ResponseEntity<ApiResponse<Long>> noLeidos() {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.noLeidosTotal()));
    }

    @GetMapping("/{solicitudId}/{canal}")
    public ResponseEntity<ApiResponse<ConversacionDTO>> abrir(@PathVariable Long solicitudId,
                                                              @PathVariable CanalConversacion canal,
                                                              @RequestParam(required = false) Long antesDe) {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.abrir(solicitudId, canal, antesDe)));
    }

    // Multipart: "texto" (opcional si hay archivos) + "archivos" (hasta 5)
    @PostMapping(value = "/{solicitudId}/{canal}/mensajes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MensajeDTO>> enviar(@PathVariable Long solicitudId,
                                                          @PathVariable CanalConversacion canal,
                                                          @RequestParam(value = "texto", required = false) String texto,
                                                          @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos) {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.enviar(solicitudId, canal, texto, archivos)));
    }

    @PostMapping("/{solicitudId}/{canal}/solicitar-documento")
    public ResponseEntity<ApiResponse<MensajeDTO>> solicitarDocumento(@PathVariable Long solicitudId,
                                                                      @PathVariable CanalConversacion canal,
                                                                      @Valid @RequestBody SolicitarDocumentoRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Documento solicitado",
                conversacionService.solicitarDocumento(solicitudId, canal, req)));
    }

    @PostMapping("/{solicitudId}/{canal}/leer")
    public ResponseEntity<ApiResponse<Void>> leer(@PathVariable Long solicitudId,
                                                  @PathVariable CanalConversacion canal,
                                                  @RequestBody Map<String, Long> body) {
        conversacionService.marcarLeido(solicitudId, canal, body.get("hastaId"));
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PatchMapping("/mensajes/{id}")
    public ResponseEntity<ApiResponse<MensajeDTO>> editar(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.editar(id, body.get("texto"))));
    }

    @DeleteMapping("/mensajes/{id}")
    public ResponseEntity<ApiResponse<MensajeDTO>> eliminar(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Mensaje eliminado", conversacionService.eliminar(id)));
    }

    // El estudiante entrega el documento que le pidieron en ese mensaje
    @PostMapping(value = "/mensajes/{id}/entregar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MensajeDTO>> entregar(@PathVariable Long id,
                                                            @RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(ApiResponse.ok("Documento entregado", conversacionService.entregarDocumento(id, archivo)));
    }

    @GetMapping("/solicitud/{solicitudId}/documentos")
    public ResponseEntity<ApiResponse<EstadoDocumentosDTO>> documentos(@PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(conversacionService.documentos(solicitudId)));
    }
}
