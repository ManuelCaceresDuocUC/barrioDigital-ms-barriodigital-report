package cl.barriodigital.barriodigital_ms_report.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ciclo de vida de una solicitud, armado con los eventos de requests.events: cuándo ingresó, en qué estado
 * está y cuándo terminó. De aquí salen los trámites por hora, el tiempo de resolución y los estados activos.
 */
@Entity
@Table(name = "REQUEST_LIFECYCLE", indexes = {
        @Index(name = "IDX_LIFECYCLE_CREATED", columnList = "CREATED_AT"),
        @Index(name = "IDX_LIFECYCLE_STATUS", columnList = "STATUS")
})
@Getter
@Setter
@NoArgsConstructor
public class RequestLifecycle {

    @Id
    @Column(name = "REQUEST_ID")
    private Long requestId;

    @Column(name = "PROCEDURE_NAME", length = 200)
    private String procedureName;

    @Column(name = "STATUS", length = 20)
    private String status;

    @Column(name = "CREATED_AT")
    private Instant createdAt;

    /** Momento en que quedó RESUELTO o RECHAZADO; nulo mientras sigue activa. */
    @Column(name = "CLOSED_AT")
    private Instant closedAt;
}
