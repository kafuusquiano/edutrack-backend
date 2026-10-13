package com.edutrack;

import com.edutrack.shared.tenant.TenantContext;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.asistente.repository.AsistenteConfigRepository;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Seeder de datos de prueba — solo activo con el perfil "dev".
 *
 * Usuarios creados:
 *   admin@edutrack.com        / admin123     (ADMIN_INSTITUCION)
 *   coordinador@edutrack.com  / admin123     (COORDINADOR)
 *   empresa1@test.com         / empresa123   (EMPRESA)
 *   empresa2@test.com         / empresa123   (EMPRESA)
 *   estudiante1@test.com      / estudiante123 (ESTUDIANTE)
 *   estudiante2@test.com      / estudiante123 (ESTUDIANTE)
 *   estudiante3@test.com      / estudiante123 (ESTUDIANTE)
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository       usuarioRepo;
    private final EmpresaRepository       empresaRepo;
    private final ConvenioRepository      convenioRepo;
    private final SolicitudRepository     solicitudRepo;
    private final RegistroHorasRepository horasRepo;
    private final DocumentoRepository     documentoRepo;
    private final EvaluacionRepository    evaluacionRepo;
    private final NotificacionRepository  notificacionRepo;
    private final AsistenteConfigRepository asistenteConfigRepo;
    private final PasswordEncoder         passwordEncoder;
    private final InstitucionService      institucionService;

    @Override
    public void run(String... args) {
        // Con Flyway la BD persiste entre arranques: solo sembrar si está vacía. La cuenta de plataforma no cuenta:
        // la crea PlataformaInicializador, que a veces arranca antes y hacía saltar el seeder en una BD nueva
        long usuariosDeInstitucion = usuarioRepo.count() - usuarioRepo.findByRol(Rol.PLATAFORMA).size();
        if (usuariosDeInstitucion > 0) {
            log.info("Datos de prueba ya cargados, se omite el seeder");
            return;
        }

        // Los datos de prueba pertenecen a la institución por defecto (DEMO)
        TenantContext.set(institucionService.resolverParaRegistro(null).getId());
        try {
            sembrar();
        } finally {
            TenantContext.clear();
        }
    }

    private void sembrar() {
        log.info("======================================");
        log.info("  EduTrack — cargando datos de prueba");
        log.info("======================================");

        // ── 1. USUARIOS ──────────────────────────────────────────────────────

        Usuario coordinador = usuarioRepo.save(Usuario.builder()
                .nombre("Coordinador EduTrack")
                .email("coordinador@edutrack.com")
                .password(passwordEncoder.encode("admin123"))
                .rol(Rol.COORDINADOR)
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        usuarioRepo.save(Usuario.builder()
                .nombre("Administrador EduTrack")
                .email("admin@edutrack.com")
                .password(passwordEncoder.encode("admin123"))
                .rol(Rol.ADMIN_INSTITUCION)
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        Usuario usuarioEmp1 = usuarioRepo.save(Usuario.builder()
                .nombre("Tech Solutions SAC")
                .email("empresa1@test.com")
                .password(passwordEncoder.encode("empresa123"))
                .rol(Rol.EMPRESA)
                .ruc("20123456789")
                .sector("Tecnología")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        Usuario usuarioEmp2 = usuarioRepo.save(Usuario.builder()
                .nombre("Innovatek Peru SRL")
                .email("empresa2@test.com")
                .password(passwordEncoder.encode("empresa123"))
                .rol(Rol.EMPRESA)
                .ruc("20987654321")
                .sector("Consultoría")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        Usuario est1 = usuarioRepo.save(Usuario.builder()
                .nombre("Ana García López")
                .email("estudiante1@test.com")
                .password(passwordEncoder.encode("estudiante123"))
                .rol(Rol.ESTUDIANTE)
                .carrera("Ingeniería de Sistemas")
                .ciclo("8")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        Usuario est2 = usuarioRepo.save(Usuario.builder()
                .nombre("Carlos Mendoza Ríos")
                .email("estudiante2@test.com")
                .password(passwordEncoder.encode("estudiante123"))
                .rol(Rol.ESTUDIANTE)
                .carrera("Ingeniería de Software")
                .ciclo("9")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        Usuario est3 = usuarioRepo.save(Usuario.builder()
                .nombre("Lucía Torres Vega")
                .email("estudiante3@test.com")
                .password(passwordEncoder.encode("estudiante123"))
                .rol(Rol.ESTUDIANTE)
                .carrera("Ingeniería de Computación")
                .ciclo("7")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());

        log.info("✓ Usuarios creados (6)");

        // ── 2. EMPRESAS ───────────────────────────────────────────────────────

        Empresa emp1 = empresaRepo.save(Empresa.builder()
                .nombre("Tech Solutions SAC")
                .ruc("20123456789")
                .sector("Tecnología")
                .direccion("Av. La Marina 2000, San Miguel, Lima")
                .telefono("01-4567890")
                .contactoNombre("Roberto Silva")
                .contactoEmail("rsilva@techsolutions.pe")
                .activa(true)
                .build());

        Empresa emp2 = empresaRepo.save(Empresa.builder()
                .nombre("Innovatek Peru SRL")
                .ruc("20987654321")
                .sector("Consultoría")
                .direccion("Calle Las Begonias 441, San Isidro, Lima")
                .telefono("01-6543210")
                .contactoNombre("María Paredes")
                .contactoEmail("mparedes@innovatek.pe")
                .activa(true)
                .build());

        // Cada usuario EMPRESA administra su empresa
        usuarioEmp1.setEmpresa(emp1);
        usuarioEmp2.setEmpresa(emp2);
        usuarioRepo.save(usuarioEmp1);
        usuarioRepo.save(usuarioEmp2);

        log.info("✓ Empresas creadas (2)");

        // ── 3. CONVENIOS ──────────────────────────────────────────────────────

        Convenio conv1 = convenioRepo.save(Convenio.builder()
                .empresa(emp1)
                .descripcion("Convenio marco de prácticas preprofesionales — área de desarrollo de software")
                .fechaInicio(LocalDate.now().minusMonths(6))
                .fechaFin(LocalDate.now().plusMonths(6))
                .estado(EstadoConvenio.VIGENTE)
                .activo(true)
                .build());

        Convenio conv2 = convenioRepo.save(Convenio.builder()
                .empresa(emp2)
                .descripcion("Convenio de prácticas en consultoría TI")
                .fechaInicio(LocalDate.now().minusMonths(2))
                .fechaFin(LocalDate.now().plusDays(20))   // por vencer pronto
                .estado(EstadoConvenio.POR_VENCER)
                .activo(true)
                .build());

        log.info("✓ Convenios creados (2)");

        // ── 4. SOLICITUDES ────────────────────────────────────────────────────

        // Solicitud 1 — PENDIENTE (est3 → emp1)
        Solicitud sol1 = solicitudRepo.save(Solicitud.builder()
                .estudiante(est3)
                .empresa(emp1)
                .convenio(conv1)
                .fechaInicio(LocalDate.now().plusDays(15))
                .fechaFin(LocalDate.now().plusMonths(3))
                .descripcion("Práctica en el área de desarrollo backend con Java y Spring Boot")
                .estado(EstadoSolicitud.PENDIENTE)
                .evaluada(false)
                .build());

        // Solicitud 2 — EN_CURSO (est1 → emp1) — con horas registradas
        Solicitud sol2 = solicitudRepo.save(Solicitud.builder()
                .estudiante(est1)
                .empresa(emp1)
                .convenio(conv1)
                .fechaInicio(LocalDate.now().minusMonths(2))
                .fechaFin(LocalDate.now().plusMonths(1))
                .descripcion("Desarrollo de módulo de reportes y dashboards")
                .estado(EstadoSolicitud.EN_CURSO)
                .evaluada(false)
                .build());

        // Solicitud 3 — FINALIZADA (est2 → emp2) — con horas y evaluaciones
        Solicitud sol3 = solicitudRepo.save(Solicitud.builder()
                .estudiante(est2)
                .empresa(emp2)
                .convenio(conv2)
                .fechaInicio(LocalDate.now().minusMonths(4))
                .fechaFin(LocalDate.now().minusDays(5))
                .descripcion("Consultoría en procesos de transformación digital")
                .estado(EstadoSolicitud.FINALIZADA)
                .evaluada(true)
                .finalizadaEn(LocalDate.now().minusDays(5).atTime(17, 0))
                .build());

        // Solicitud 4 — RECHAZADA (est3 → emp2)
        Solicitud sol4 = solicitudRepo.save(Solicitud.builder()
                .estudiante(est3)
                .empresa(emp2)
                .convenio(null)
                .fechaInicio(LocalDate.now().plusDays(10))
                .fechaFin(LocalDate.now().plusMonths(2))
                .descripcion("Práctica en análisis de datos")
                .estado(EstadoSolicitud.RECHAZADA)
                .evaluada(false)
                .build());

        log.info("✓ Solicitudes creadas (4)");

        // ── 5. REGISTRO DE HORAS (sol2 y sol3) ───────────────────────────────

        // Horas de sol2 — EN_CURSO (est1 @ emp1)
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol2).fecha(LocalDate.now().minusDays(30))
                .horas(8).descripcion("Levantamiento de requerimientos del módulo de reportes").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol2).fecha(LocalDate.now().minusDays(28))
                .horas(8).descripcion("Diseño del esquema de base de datos para reportes").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol2).fecha(LocalDate.now().minusDays(25))
                .horas(6).descripcion("Implementación de endpoints REST para el módulo").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol2).fecha(LocalDate.now().minusDays(20))
                .horas(8).descripcion("Integración con frontend y pruebas").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol2).fecha(LocalDate.now().minusDays(15))
                .horas(7).descripcion("Corrección de bugs y documentación").build());

        // Horas de sol3 — FINALIZADA (est2 @ emp2): 160 h en total
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(4))
                .horas(8).descripcion("Análisis inicial de procesos de negocio").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(4).plusDays(5))
                .horas(8).descripcion("Elaboración de diagnóstico de transformación digital").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(3))
                .horas(8).descripcion("Implementación de herramientas colaborativas").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(3).plusDays(10))
                .horas(8).descripcion("Capacitación al equipo en nuevas plataformas").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(2))
                .horas(8).descripcion("Seguimiento y ajuste de métricas de adopción").build());
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol3).fecha(LocalDate.now().minusMonths(1))
                .horas(8).descripcion("Informe final y presentación de resultados").build());

        // El historial de ejemplo ya fue revisado por la empresa: aprobado (con el valor por defecto quedaba
        // PENDIENTE en una BD nueva, y la práctica finalizada aparecía con sus horas sin aprobar)
        var historial = horasRepo.findAll();
        historial.forEach(h -> {
            h.setEstado(EstadoHoras.APROBADO);
            h.setRevisadoEn(h.getFecha().atTime(18, 0));
        });
        horasRepo.saveAll(historial);

        log.info("✓ Registros de horas creados (11, aprobados)");

        // ── 5b. PRÁCTICA PARA PROBAR EL CIERRE (est4 → emp2) ─────────────────
        // 472 de 480 horas aprobadas y un registro de 8 h pendiente: al aprobarlo se completan las horas, se avisa
        // a la empresa y al supervisor, y se puede finalizar, evaluar y emitir la constancia (sin evaluaciones previas)
        Usuario est4 = usuarioRepo.save(Usuario.builder()
                .nombre("Diego Ramírez Soto")
                .email("estudiante4@test.com")
                .password(passwordEncoder.encode("estudiante123"))
                .rol(Rol.ESTUDIANTE)
                .carrera("Ingeniería Industrial")
                .ciclo("9")
                .activo(true)
                .emailVerificado(true)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build());
        Solicitud sol5 = solicitudRepo.save(Solicitud.builder()
                .estudiante(est4)
                .empresa(emp2)
                .convenio(conv2)
                .fechaInicio(LocalDate.now().minusMonths(4))
                .fechaFin(LocalDate.now().plusDays(7))
                .descripcion("Mejora de procesos logísticos del almacén central")
                .estado(EstadoSolicitud.EN_CURSO)
                .evaluada(false)
                .build());
        for (int i = 0; i < 59; i++) {
            horasRepo.save(RegistroHoras.builder()
                    .solicitud(sol5).fecha(LocalDate.now().minusDays(100 - i))
                    .horas(8).descripcion("Jornada de práctica en el almacén central")
                    .estado(EstadoHoras.APROBADO).build());
        }
        horasRepo.save(RegistroHoras.builder()
                .solicitud(sol5).fecha(LocalDate.now().minusDays(1))
                .horas(8).descripcion("Cierre del informe de mejora de procesos").build());
        log.info("✓ Práctica para probar el cierre creada (estudiante4@test.com: 472 de 480 h aprobadas, 8 h por revisar)");

        // ── 6. DOCUMENTOS ─────────────────────────────────────────────────────

        documentoRepo.save(Documento.builder()
                .solicitud(sol2)
                .tipo(TipoDocumento.CARTA_PRESENTACION)
                .nombre("Carta_Presentacion_Ana_Garcia.pdf")
                .url("https://res.cloudinary.com/demo/image/upload/sample.pdf")
                .publicId("edutrack/docs/carta_ana_garcia")
                .build());

        documentoRepo.save(Documento.builder()
                .solicitud(sol3)
                .tipo(TipoDocumento.CARTA_PRESENTACION)
                .nombre("Carta_Presentacion_Carlos_Mendoza.pdf")
                .url("https://res.cloudinary.com/demo/image/upload/sample.pdf")
                .publicId("edutrack/docs/carta_carlos_mendoza")
                .build());

        documentoRepo.save(Documento.builder()
                .solicitud(sol3)
                .tipo(TipoDocumento.INFORME_FINAL)
                .nombre("Informe_Final_Carlos_Mendoza.pdf")
                .url("https://res.cloudinary.com/demo/image/upload/sample.pdf")
                .publicId("edutrack/docs/informe_carlos_mendoza")
                .build());

        log.info("✓ Documentos creados (3)");

        // ── 7. EVALUACIONES (sol3 — FINALIZADA) ──────────────────────────────

        evaluacionRepo.save(Evaluacion.builder()
                .solicitud(sol3)
                .tipo(TipoEvaluacion.EMPRESA_A_ESTUDIANTE)
                .puntualidad(5).responsabilidad(5)
                .trabajoEquipo(4).conocimientos(5).comunicacion(4)
                .comentario("Excelente practicante, muy comprometido con los objetivos del área.")
                .build());

        evaluacionRepo.save(Evaluacion.builder()
                .solicitud(sol3)
                .tipo(TipoEvaluacion.ESTUDIANTE_A_EMPRESA)
                .puntualidad(4).responsabilidad(5)
                .trabajoEquipo(5).conocimientos(4).comunicacion(5)
                .comentario("Muy buena experiencia, aprendí mucho sobre transformación digital.")
                .build());

        log.info("✓ Evaluaciones creadas (2)");

        // ── 8. NOTIFICACIONES ─────────────────────────────────────────────────

        notificacionRepo.save(Notificacion.builder()
                .usuario(est3)
                .titulo("Solicitud enviada")
                .mensaje("Tu solicitud a Tech Solutions SAC ha sido enviada correctamente.")
                .tipo("INFO").leida(false).build());

        notificacionRepo.save(Notificacion.builder()
                .usuario(est3)
                .titulo("Solicitud rechazada")
                .mensaje("Tu solicitud a Innovatek Peru SRL ha sido rechazada. Revisa los requisitos.")
                .tipo("ALERTA").leida(false).build());

        notificacionRepo.save(Notificacion.builder()
                .usuario(est1)
                .titulo("Práctica en curso")
                .mensaje("Tu práctica en Tech Solutions SAC está activa. ¡Sigue registrando tus horas!")
                .tipo("EXITO").leida(false).build());

        notificacionRepo.save(Notificacion.builder()
                .usuario(est2)
                .titulo("Práctica finalizada")
                .mensaje("Tu práctica en Innovatek Peru SRL ha finalizado. Ya puedes descargar tu informe.")
                .tipo("EXITO").leida(true).build());

        notificacionRepo.save(Notificacion.builder()
                .usuario(coordinador)
                .titulo("Nueva solicitud pendiente")
                .mensaje("Lucía Torres Vega ha enviado una solicitud a Tech Solutions SAC que requiere revisión.")
                .tipo("INFO").leida(false).build());

        notificacionRepo.save(Notificacion.builder()
                .usuario(coordinador)
                .titulo("Convenio por vencer")
                .mensaje("El convenio con Innovatek Peru SRL vence en menos de 30 días.")
                .tipo("ALERTA").leida(false).build());

        log.info("✓ Notificaciones creadas (6)");

        // ── 9. ASISTENTE CONFIG (coordinador) ─────────────────────────────────

        asistenteConfigRepo.save(AsistenteConfig.builder()
                .usuario(coordinador)
                .puedeVerSolicitudes(true)
                .puedeVerHoras(true)
                .puedeVerDocumentos(true)
                .puedeVerUsuarios(true)
                .puedeCrearRegistros(false)
                .puedeCambiarEstados(false)
                .puedeEliminar(false)
                .build());

        log.info("✓ AsistenteConfig creada para coordinador");

        log.info("======================================");
        log.info("  Datos de prueba cargados con éxito");
        log.info("======================================");
        log.info("  admin@edutrack.com        → admin123");
        log.info("  coordinador@edutrack.com  → admin123");
        log.info("  empresa1@test.com         → empresa123");
        log.info("  empresa2@test.com         → empresa123");
        log.info("  estudiante1@test.com      → estudiante123");
        log.info("  estudiante2@test.com      → estudiante123");
        log.info("  estudiante3@test.com      → estudiante123");
        log.info("======================================");
    }
}