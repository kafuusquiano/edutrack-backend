package com.edutrack.modules.reporte.service;
// Lógica de agregación de datos y exportación Excel (Apache POI)
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.reporte.dto.ReporteDTO;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReporteService {

    private final SolicitudRepository    solicitudRepository;
    private final ConvenioRepository     convenioRepository;
    private final RegistroHorasRepository horasRepository;
    private final InstitucionService     institucionService;

    public ReporteDTO getKPIs() {
        List<Solicitud> todas = solicitudRepository.findAll();
        return ReporteDTO.builder()
                .total((long) todas.size())
                .pendientes(solicitudRepository.countByEstado(EstadoSolicitud.PENDIENTE))
                .aprobadas(solicitudRepository.countByEstado(EstadoSolicitud.APROBADA))
                .enCurso(solicitudRepository.countByEstado(EstadoSolicitud.EN_CURSO))
                .finalizadas(solicitudRepository.countByEstado(EstadoSolicitud.FINALIZADA))
                .rechazadas(solicitudRepository.countByEstado(EstadoSolicitud.RECHAZADA))
                .convenios((long) convenioRepository.findAll().size())
                .porVencer((long) convenioRepository.findConveniosPorVencer(
                        LocalDate.now(), LocalDate.now().plusDays(30)).size())
                .build();
    }

    public List<Map<String, Object>> getEstudiantesRiesgo() {
        return solicitudRepository.findByEstado(EstadoSolicitud.EN_CURSO).stream()
                .map(s -> {
                    Integer horas = horasRepository.sumHorasBySolicitudId(s.getId());
                    return Map.<String, Object>of(
                            "id",              s.getEstudiante().getId(),
                            "nombre",          s.getEstudiante().getNombre(),
                            "email",           s.getEstudiante().getEmail(),
                            "horasAcumuladas", horas,
                            "horasRequeridas", institucionService.getHorasRequeridas(s.getInstitucionId())
                    );
                })
                // En riesgo: menos de la mitad de las horas requeridas
                .filter(m -> (Integer) m.get("horasAcumuladas") * 2 < (Integer) m.get("horasRequeridas"))
                .collect(Collectors.toList());
    }

    public byte[] exportarExcel() throws IOException {
        List<Solicitud> solicitudes = solicitudRepository.findAll();

        try (Workbook workbook = new XSSFWorkbook()) {
            // ── Hoja 1: Solicitudes
            Sheet sheet1 = workbook.createSheet("Solicitudes");
            CellStyle headerStyle = crearEstiloEncabezado(workbook);

            Row header1 = sheet1.createRow(0);
            String[] cols1 = {"ID", "Estudiante", "Carrera", "Empresa",
                               "Fecha Inicio", "Fecha Fin", "Estado", "Horas Acumuladas"};
            for (int i = 0; i < cols1.length; i++) {
                Cell cell = header1.createCell(i);
                cell.setCellValue(cols1[i]);
                cell.setCellStyle(headerStyle);
                sheet1.setColumnWidth(i, 5000);
            }

            int rowNum = 1;
            for (Solicitud s : solicitudes) {
                Row row = sheet1.createRow(rowNum++);
                Integer horas = horasRepository.sumHorasBySolicitudId(s.getId());
                row.createCell(0).setCellValue(s.getId());
                row.createCell(1).setCellValue(s.getEstudiante().getNombre());
                row.createCell(2).setCellValue(s.getEstudiante().getCarrera() != null ? s.getEstudiante().getCarrera() : "—");
                row.createCell(3).setCellValue(s.getEmpresa().getNombre());
                row.createCell(4).setCellValue(s.getFechaInicio().toString());
                row.createCell(5).setCellValue(s.getFechaFin().toString());
                row.createCell(6).setCellValue(s.getEstado().name());
                row.createCell(7).setCellValue(horas);
            }

            // ── Hoja 2: KPIs
            Sheet sheet2 = workbook.createSheet("KPIs");
            Row kpiHeader = sheet2.createRow(0);
            String[] colsKpi = {"Indicador", "Valor"};
            for (int i = 0; i < colsKpi.length; i++) {
                Cell cell = kpiHeader.createCell(i);
                cell.setCellValue(colsKpi[i]);
                cell.setCellStyle(headerStyle);
                sheet2.setColumnWidth(i, 6000);
            }

            ReporteDTO kpis = getKPIs();
            String[][] kpiData = {
                {"Total solicitudes",     String.valueOf(kpis.getTotal())},
                {"Pendientes",            String.valueOf(kpis.getPendientes())},
                {"Aprobadas",             String.valueOf(kpis.getAprobadas())},
                {"En curso",              String.valueOf(kpis.getEnCurso())},
                {"Finalizadas",           String.valueOf(kpis.getFinalizadas())},
                {"Rechazadas",            String.valueOf(kpis.getRechazadas())},
                {"Convenios activos",     String.valueOf(kpis.getConvenios())},
                {"Convenios por vencer",  String.valueOf(kpis.getPorVencer())},
            };

            for (int i = 0; i < kpiData.length; i++) {
                Row row = sheet2.createRow(i + 1);
                row.createCell(0).setCellValue(kpiData[i][0]);
                row.createCell(1).setCellValue(kpiData[i][1]);
            }

            // ── Serializar a bytes
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private CellStyle crearEstiloEncabezado(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }
}