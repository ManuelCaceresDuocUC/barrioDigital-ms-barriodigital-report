package cl.barriodigital.barriodigital_ms_report.service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ActiveStatus;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.HourlyPoint;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ProcedureResolution;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ResolutionTime;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository.ResolvedRequest;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository.StatusCount;
import lombok.RequiredArgsConstructor;

/** Cifras del panel de operaciones: trámites por hora, tiempo de resolución y estados activos. */
@Service
@RequiredArgsConstructor
public class OperationsService {

    /** Estados en los que una solicitud sigue activa, en el orden del flujo. */
    static final List<String> ACTIVE_STATUSES = List.of("INGRESADO", "ADMITIDO", "EN_GESTION", "EN_TERRENO");

    /** El tiempo de resolución considera lo resuelto en este período. */
    static final Duration RESOLUTION_WINDOW = Duration.ofDays(30);

    private final RequestLifecycleRepository lifecycles;

    /** Ingresos por hora de las últimas {@code hours} horas (la hora en curso incluida), con ceros donde no hubo. */
    @Transactional(readOnly = true)
    public List<HourlyPoint> hourly(int hours, Instant now) {
        Instant currentHour = now.truncatedTo(ChronoUnit.HOURS);
        Instant first = currentHour.minus(hours - 1L, ChronoUnit.HOURS);

        Map<Instant, Long> counts = new LinkedHashMap<>();
        for (int i = 0; i < hours; i++) {
            counts.put(first.plus(i, ChronoUnit.HOURS), 0L);
        }
        for (Instant created : lifecycles.findCreatedSince(first)) {
            counts.computeIfPresent(created.truncatedTo(ChronoUnit.HOURS), (hour, n) -> n + 1);
        }
        List<HourlyPoint> points = new ArrayList<>();
        counts.forEach((hour, n) -> points.add(new HourlyPoint(hour, n)));
        return points;
    }

    /** Promedio de ingreso a resuelto, en total y por trámite (el más lento primero). */
    @Transactional(readOnly = true)
    public ResolutionTime resolutionTime(Instant now) {
        List<ResolvedRequest> resolved = lifecycles.findResolvedSince(now.minus(RESOLUTION_WINDOW));
        if (resolved.isEmpty()) {
            return new ResolutionTime(0, null, List.of());
        }
        Map<String, List<Double>> byProcedure = new LinkedHashMap<>();
        double total = 0;
        for (ResolvedRequest r : resolved) {
            double minutes = Math.max(0, Duration.between(r.getCreatedAt(), r.getClosedAt()).toSeconds() / 60.0);
            total += minutes;
            String name = r.getProcedureName() == null || r.getProcedureName().isBlank() ? "Sin tipo" : r.getProcedureName();
            byProcedure.computeIfAbsent(name, k -> new ArrayList<>()).add(minutes);
        }
        List<ProcedureResolution> rows = byProcedure.entrySet().stream()
                .map(e -> new ProcedureResolution(e.getKey(), e.getValue().size(),
                        round(e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0))))
                .sorted(Comparator.comparingDouble(ProcedureResolution::averageMinutes).reversed())
                .toList();
        return new ResolutionTime(resolved.size(), round(total / resolved.size()), rows);
    }

    /** Solicitudes hoy en cada estado activo; los estados sin solicitudes figuran con 0. */
    @Transactional(readOnly = true)
    public List<ActiveStatus> activeStatuses() {
        Map<String, Long> counts = new LinkedHashMap<>();
        ACTIVE_STATUSES.forEach(s -> counts.put(s, 0L));
        for (StatusCount row : lifecycles.countByStatus()) {
            counts.computeIfPresent(row.getStatus(), (s, n) -> row.getTotal());
        }
        List<ActiveStatus> result = new ArrayList<>();
        counts.forEach((status, n) -> result.add(new ActiveStatus(status, n)));
        return result;
    }

    private static double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
