package cl.barriodigital.barriodigital_ms_report.dto;

import java.time.Instant;
import java.util.List;

/** Respuestas del panel de operaciones. */
public final class OperationsDtos {

    private OperationsDtos() {
    }

    /** Solicitudes ingresadas en la hora que empieza en {@code hour}. */
    public record HourlyPoint(Instant hour, long count) {
    }

    /** Tiempo promedio de resolución (de ingreso a resuelto), en minutos. */
    public record ProcedureResolution(String procedure, long resolvedCount, double averageMinutes) {
    }

    /** {@code averageMinutes} es nulo mientras no haya solicitudes resueltas. */
    public record ResolutionTime(long resolvedCount, Double averageMinutes, List<ProcedureResolution> byProcedure) {
    }

    public record ActiveStatus(String status, long count) {
    }
}
