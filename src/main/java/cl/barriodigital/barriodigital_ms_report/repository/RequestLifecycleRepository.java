package cl.barriodigital.barriodigital_ms_report.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import cl.barriodigital.barriodigital_ms_report.entity.RequestLifecycle;

@Repository
public interface RequestLifecycleRepository extends JpaRepository<RequestLifecycle, Long> {

    /** Momentos de ingreso desde una fecha; se agrupan por hora en el servicio. */
    @Query("SELECT r.createdAt FROM RequestLifecycle r WHERE r.createdAt >= :since")
    List<Instant> findCreatedSince(@Param("since") Instant since);

    @Query("SELECT r.status AS status, COUNT(r) AS total FROM RequestLifecycle r GROUP BY r.status")
    List<StatusCount> countByStatus();

    /** Solicitudes resueltas desde una fecha, con su ingreso y su cierre. */
    @Query("SELECT r.procedureName AS procedureName, r.createdAt AS createdAt, r.closedAt AS closedAt "
            + "FROM RequestLifecycle r "
            + "WHERE r.status = 'RESUELTO' AND r.createdAt IS NOT NULL AND r.closedAt IS NOT NULL "
            + "AND r.closedAt >= :since")
    List<ResolvedRequest> findResolvedSince(@Param("since") Instant since);

    interface StatusCount {
        String getStatus();

        Long getTotal();
    }

    interface ResolvedRequest {
        String getProcedureName();

        Instant getCreatedAt();

        Instant getClosedAt();
    }
}
