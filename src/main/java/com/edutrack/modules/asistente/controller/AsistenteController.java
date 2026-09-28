package com.edutrack.modules.asistente.controller;

import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.asistente.dto.ChatRequest;
import com.edutrack.modules.asistente.dto.ChatResponse;
import com.edutrack.modules.asistente.service.AsistenteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/asistente")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ESTUDIANTE')")   
public class AsistenteController {

    private final AsistenteService asistenteService;

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<ChatResponse>> chat(
            @RequestBody ChatRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        ChatResponse response = asistenteService.chat(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}