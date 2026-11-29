package cl.barriodigital.barriodigital_ms_report.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ActiveStatus;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.HourlyPoint;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ResolutionTime;
import cl.barriodigital.barriodigital_ms_report.entity.ProcedureMetric;
import cl.barriodigital.barriodigital_ms_report.repository.ProcedureMetricRepository;
import cl.barriodigital.barriodigital_ms_report.service.OperationsService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private static final int MAX_HOURS = 72;

    private final ProcedureMetricRepository metricRepository;
    private final OperationsService operations;

    // GET /api/report/kpis
    @GetMapping("/kpis")
    public ResponseEntity<ProcedureMetricRepository.KpiSummary> getKpis() {
        return ResponseEntity.ok(metricRepository.getGlobalKpis());
    }

    // GET /api/report/top-procedures
    @GetMapping("/top-procedures")
    public ResponseEntity<List<ProcedureMetric>> getTopProcedures() {
        return ResponseEntity.ok(metricRepository.findAllByOrderByTotalRequestsDesc());
    }

    // GET /api/report/hourly?hours=24: solicitudes ingresadas por hora
    @GetMapping("/hourly")
    public ResponseEntity<List<HourlyPoint>> getHourly(@RequestParam(defaultValue = "24") int hours) {
        int clamped = Math.min(Math.max(hours, 1), MAX_HOURS);
        return ResponseEntity.ok(operations.hourly(clamped, Instant.now()));
    }

    // GET /api/report/resolution-time: promedio de ingreso a resuelto (últimos 30 días)
    @GetMapping("/resolution-time")
    public ResponseEntity<ResolutionTime> getResolutionTime() {
        return ResponseEntity.ok(operations.resolutionTime(Instant.now()));
    }

    // GET /api/report/active-statuses: solicitudes hoy en cada estado activo
    @GetMapping("/active-statuses")
    public ResponseEntity<List<ActiveStatus>> getActiveStatuses() {
        return ResponseEntity.ok(operations.activeStatuses());
    }
}
