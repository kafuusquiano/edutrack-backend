package com.edutrack.modules.asistente.controller;

import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.asistente.dto.AsistenteConfigDTO;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.asistente.service.AsistenteConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/asistente/config")
@RequiredArgsConstructor
public class AsistenteConfigController {

    private final AsistenteConfigService configService;

    @GetMapping
    public ResponseEntity<ApiResponse<AsistenteConfigDTO>> getConfig(
            @AuthenticationPrincipal UserDetails userDetails) {
        AsistenteConfigDTO config = configService.getOrCreateDTO(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(config));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<AsistenteConfigDTO>> updateConfig(
            @RequestBody AsistenteConfigDTO body,
            @AuthenticationPrincipal UserDetails userDetails) {
        AsistenteConfigDTO updated = configService.updateDTO(userDetails.getUsername(), body);
        return ResponseEntity.ok(ApiResponse.ok(updated));
    }
}