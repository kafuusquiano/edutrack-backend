package com.edutrack.config.modulos;

import com.edutrack.shared.response.RespuestaHttp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;
import java.util.Map;

/** Responde 404 en los endpoints de un módulo opcional apagado (ver ModulosOpcionales). */
@Configuration
@EnableConfigurationProperties(ModulosOpcionales.class)
@RequiredArgsConstructor
public class FiltroModulos implements WebMvcConfigurer, HandlerInterceptor {

    private final ModulosOpcionales modulos;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        Map<String, Boolean> estado = modulos.estado();
        for (Map.Entry<String, List<String>> e : ModulosOpcionales.RUTAS.entrySet()) {
            if (estado.get(e.getKey())) continue;
            for (String prefijo : e.getValue()) {
                if (ruta.equals(prefijo) || ruta.startsWith(prefijo + "/")) {
                    RespuestaHttp.error(response, HttpServletResponse.SC_NOT_FOUND,
                            "Este módulo no está disponible en esta instalación");
                    return false;
                }
            }
        }
        return true;
    }
}
