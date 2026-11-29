package cl.barriodigital.barriodigital_ms_report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import cl.barriodigital.barriodigital_ms_report.dto.RequestEvent;
import cl.barriodigital.barriodigital_ms_report.entity.ProcedureMetric;
import cl.barriodigital.barriodigital_ms_report.entity.ProcessedEvent;
import cl.barriodigital.barriodigital_ms_report.entity.RequestLifecycle;
import cl.barriodigital.barriodigital_ms_report.repository.ProcedureMetricRepository;
import cl.barriodigital.barriodigital_ms_report.repository.ProcessedEventRepository;
import cl.barriodigital.barriodigital_ms_report.repository.RequestLifecycleRepository;

class MetricsServiceTest {

    private ProcedureMetricRepository metrics;
    private ProcessedEventRepository processed;
    private RequestLifecycleRepository lifecycles;
    private MetricsService service;

    @BeforeEach
    void setUp() {
        metrics = mock(ProcedureMetricRepository.class);
        processed = mock(ProcessedEventRepository.class);
        lifecycles = mock(RequestLifecycleRepository.class);
        service = new MetricsService(metrics, processed, lifecycles);
        when(metrics.findByActionName(anyString())).thenReturn(Optional.empty());
    }

    private static RequestEvent event(String id, String type, String procedure, String status) {
        RequestEvent event = new RequestEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setProcedureType(procedure);
        event.setStatus(status);
        return event;
    }

    private ProcedureMetric savedMetric() {
        ArgumentCaptor<ProcedureMetric> captor = ArgumentCaptor.forClass(ProcedureMetric.class);
        verify(metrics).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void unTramiteIngresadoSumaAlTotalDeSuTipo() {
        assertThat(service.apply(event("e1", RequestEvent.CREATED, "Poda de árbol", "INGRESADO"))).isTrue();

        ProcedureMetric metric = savedMetric();
        assertThat(metric.getActionName()).isEqualTo("Poda de árbol");
        assertThat(metric.getTotalRequests()).isEqualTo(1);
        assertThat(metric.getSuccessCount()).isZero();
        verify(processed).save(any(ProcessedEvent.class));
    }

    @Test
    void resueltoSumaExitoYRechazadoSumaFallido() {
        ProcedureMetric existing = ProcedureMetric.builder()
                .actionName("Poda").totalRequests(5L).successCount(2L).failedCount(1L).build();
        when(metrics.findByActionName("Poda")).thenReturn(Optional.of(existing));

        service.apply(event("e1", RequestEvent.STATUS_CHANGED, "Poda", "RESUELTO"));
        service.apply(event("e2", RequestEvent.STATUS_CHANGED, "Poda", "RECHAZADO"));

        assertThat(existing.getSuccessCount()).isEqualTo(3);
        assertThat(existing.getFailedCount()).isEqualTo(2);
        assertThat(existing.getTotalRequests()).isEqualTo(5);
    }

    @Test
    void losEstadosIntermediosNoCambianLasMetricasPeroSiQuedanRegistrados() {
        assertThat(service.apply(event("e1", RequestEvent.STATUS_CHANGED, "Poda", "EN_TERRENO"))).isTrue();

        verify(metrics, never()).save(any());
        verify(processed).save(any(ProcessedEvent.class));
    }

    @Test
    void unEventoRepetidoNoSeCuentaDosVeces() {
        when(processed.existsById("e1")).thenReturn(true);

        assertThat(service.apply(event("e1", RequestEvent.CREATED, "Poda", "INGRESADO"))).isFalse();

        verify(metrics, never()).save(any());
        verify(processed, never()).save(any());
    }

    @Test
    void unEventoSinTipoDeTramiteSeCuentaComoSinTipo() {
        service.apply(event("e1", RequestEvent.CREATED, null, "INGRESADO"));

        assertThat(savedMetric().getActionName()).isEqualTo("Sin tipo");
    }

    @Test
    void unEventoIncompletoSeDescarta() {
        assertThat(service.apply(event(null, RequestEvent.CREATED, "Poda", "INGRESADO"))).isFalse();
        assertThat(service.apply(event("e1", " ", "Poda", "INGRESADO"))).isFalse();
        assertThat(service.apply(null)).isFalse();

        verify(metrics, never()).save(any());
    }

    @Test
    void unTipoDeEventoDesconocidoNoRompeNiCambiaMetricas() {
        assertThat(service.apply(event("e1", "OTRO", "Poda", "INGRESADO"))).isTrue();

        verify(metrics, never()).save(any());
    }

    private static RequestEvent lifecycleEvent(String id, String type, String status, String occurredAt) {
        RequestEvent event = event(id, type, "Poda de árbol", status);
        event.setRequestId(7L);
        event.setOccurredAt(occurredAt);
        return event;
    }

    private RequestLifecycle savedLifecycle() {
        ArgumentCaptor<RequestLifecycle> captor = ArgumentCaptor.forClass(RequestLifecycle.class);
        verify(lifecycles).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void elIngresoCreaElCicloDeVidaConSuHora() {
        service.apply(lifecycleEvent("e1", RequestEvent.CREATED, "INGRESADO", "2026-11-28T14:30:00Z"));

        RequestLifecycle lifecycle = savedLifecycle();
        assertThat(lifecycle.getRequestId()).isEqualTo(7L);
        assertThat(lifecycle.getProcedureName()).isEqualTo("Poda de árbol");
        assertThat(lifecycle.getStatus()).isEqualTo("INGRESADO");
        assertThat(lifecycle.getCreatedAt()).isEqualTo(java.time.Instant.parse("2026-11-28T14:30:00Z"));
        assertThat(lifecycle.getClosedAt()).isNull();
    }

    @Test
    void resolverCierraElCicloDeVida() {
        RequestLifecycle existing = new RequestLifecycle();
        existing.setRequestId(7L);
        existing.setStatus("EN_TERRENO");
        existing.setCreatedAt(java.time.Instant.parse("2026-11-28T14:30:00Z"));
        when(lifecycles.findById(7L)).thenReturn(Optional.of(existing));

        service.apply(lifecycleEvent("e2", RequestEvent.STATUS_CHANGED, "RESUELTO", "2026-11-28T16:00:00Z"));

        RequestLifecycle lifecycle = savedLifecycle();
        assertThat(lifecycle.getStatus()).isEqualTo("RESUELTO");
        assertThat(lifecycle.getClosedAt()).isEqualTo(java.time.Instant.parse("2026-11-28T16:00:00Z"));
        assertThat(lifecycle.getCreatedAt()).isEqualTo(java.time.Instant.parse("2026-11-28T14:30:00Z"));
    }

    @Test
    void unEventoSinIdDeSolicitudNoTocaElCicloDeVida() {
        service.apply(event("e3", RequestEvent.CREATED, "Poda de árbol", "INGRESADO"));

        verify(lifecycles, never()).save(any(RequestLifecycle.class));
    }

    @Test
    void unaFechaInvalidaNoRompeElConteo() {
        assertThat(service.apply(lifecycleEvent("e4", RequestEvent.CREATED, "INGRESADO", "no-es-fecha"))).isTrue();

        assertThat(savedLifecycle().getCreatedAt()).isNotNull();
    }
}
