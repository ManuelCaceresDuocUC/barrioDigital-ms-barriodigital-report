package cl.barriodigital.barriodigital_ms_report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ActiveStatus;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.HourlyPoint;
import cl.barriodigital.barriodigital_ms_report.dto.OperationsDtos.ResolutionTime;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository.ResolvedRequest;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository.StatusCount;

class OperationsServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-28T15:20:00Z");

    private final RequestLifecycleRepository lifecycles = mock(RequestLifecycleRepository.class);
    private final OperationsService service = new OperationsService(lifecycles);

    private static ResolvedRequest resolved(String procedure, String created, String closed) {
        ResolvedRequest r = mock(ResolvedRequest.class);
        when(r.getProcedureName()).thenReturn(procedure);
        when(r.getCreatedAt()).thenReturn(Instant.parse(created));
        when(r.getClosedAt()).thenReturn(Instant.parse(closed));
        return r;
    }

    private static StatusCount count(String status, long total) {
        StatusCount c = mock(StatusCount.class);
        when(c.getStatus()).thenReturn(status);
        when(c.getTotal()).thenReturn(total);
        return c;
    }

    @Test
    void tramitesPorHoraLlenaConCerosLasHorasSinIngresos() {
        when(lifecycles.findCreatedSince(any())).thenReturn(List.of(
                Instant.parse("2026-11-28T15:05:00Z"), Instant.parse("2026-11-28T15:55:00Z"),
                Instant.parse("2026-11-28T13:10:00Z")));

        List<HourlyPoint> points = service.hourly(4, NOW);

        assertThat(points).extracting(HourlyPoint::hour).containsExactly(
                Instant.parse("2026-11-28T12:00:00Z"), Instant.parse("2026-11-28T13:00:00Z"),
                Instant.parse("2026-11-28T14:00:00Z"), Instant.parse("2026-11-28T15:00:00Z"));
        assertThat(points).extracting(HourlyPoint::count).containsExactly(0L, 1L, 0L, 2L);
    }

    @Test
    void sinSolicitudesResueltasNoHayPromedio() {
        when(lifecycles.findResolvedSince(any())).thenReturn(List.of());

        ResolutionTime result = service.resolutionTime(NOW);

        assertThat(result.resolvedCount()).isZero();
        assertThat(result.averageMinutes()).isNull();
        assertThat(result.byProcedure()).isEmpty();
    }

    @Test
    void elTiempoDeResolucionSeAgrupaPorTramiteYOrdenaDelMasLento() {
        // Los mocks se arman antes: crear uno dentro de thenReturn(...) deja un stubbing a medias.
        List<ResolvedRequest> rows = List.of(
                resolved("Poda", "2026-11-28T10:00:00Z", "2026-11-28T11:00:00Z"),
                resolved("Poda", "2026-11-28T10:00:00Z", "2026-11-28T13:00:00Z"),
                resolved("Luminaria", "2026-11-28T10:00:00Z", "2026-11-28T10:30:00Z"));
        when(lifecycles.findResolvedSince(any())).thenReturn(rows);

        ResolutionTime result = service.resolutionTime(NOW);

        assertThat(result.resolvedCount()).isEqualTo(3);
        assertThat(result.averageMinutes()).isEqualTo(110.0);
        assertThat(result.byProcedure()).hasSize(2);
        assertThat(result.byProcedure().get(0).procedure()).isEqualTo("Poda");
        assertThat(result.byProcedure().get(0).averageMinutes()).isEqualTo(120.0);
        assertThat(result.byProcedure().get(1).averageMinutes()).isEqualTo(30.0);
    }

    @Test
    void losEstadosActivosIncluyenCerosYDescartanLosFinales() {
        List<StatusCount> rows = List.of(
                count("ADMITIDO", 4), count("EN_TERRENO", 2), count("RESUELTO", 50), count("RECHAZADO", 3));
        when(lifecycles.countByStatus()).thenReturn(rows);

        List<ActiveStatus> result = service.activeStatuses();

        assertThat(result).extracting(ActiveStatus::status)
                .containsExactly("INGRESADO", "ADMITIDO", "EN_GESTION", "EN_TERRENO");
        assertThat(result).extracting(ActiveStatus::count).containsExactly(0L, 4L, 0L, 2L);
    }
}
