package com.intellicore.repository;

import com.intellicore.entity.ApiRequestLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ApiRequestLogRepository extends JpaRepository<ApiRequestLog, Long>, JpaSpecificationExecutor<ApiRequestLog> {

    @EntityGraph(attributePaths = {"apiDefinition", "user"})
    Page<ApiRequestLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"apiDefinition", "user"})
    Page<ApiRequestLog> findAll(Specification<ApiRequestLog> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"apiDefinition", "user"})
    List<ApiRequestLog> findTop10ByOrderByCreatedAtDesc();

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.createdAt >= :since")
    long countSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.statusCode >= 200 AND l.statusCode < 400")
    long countAllSuccessful();

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.statusCode >= 400")
    long countAllFailed();

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.statusCode >= 200 AND l.statusCode < 400 AND l.createdAt >= :since")
    long countSuccessfulSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.statusCode >= 400 AND l.createdAt >= :since")
    long countErrorsSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(l) FROM ApiRequestLog l WHERE l.suspicious = true AND l.createdAt >= :since")
    long countSuspiciousSince(@Param("since") LocalDateTime since);

    @Query("SELECT AVG(l.durationMs) FROM ApiRequestLog l WHERE l.durationMs IS NOT NULL")
    Double avgDurationMsAll();

    @Query("SELECT AVG(l.durationMs) FROM ApiRequestLog l WHERE l.createdAt >= :since AND l.durationMs IS NOT NULL")
    Double avgDurationMsSince(@Param("since") LocalDateTime since);

    @Query("SELECT a.name, COUNT(l), SUM(CASE WHEN l.statusCode >= 400 THEN 1 ELSE 0 END), AVG(l.durationMs) " +
           "FROM ApiRequestLog l JOIN l.apiDefinition a " +
           "WHERE l.createdAt >= :since GROUP BY a.name ORDER BY COUNT(l) DESC")
    List<Object[]> countGroupedByApi(@Param("since") LocalDateTime since);

    @Query("SELECT l.method, COUNT(l) FROM ApiRequestLog l " +
           "WHERE l.createdAt >= :since GROUP BY l.method ORDER BY COUNT(l) DESC")
    List<Object[]> countGroupedByMethod(@Param("since") LocalDateTime since);

    @Query("SELECT COALESCE(u.username, 'API Key / Anonymous'), COUNT(l), SUM(CASE WHEN l.statusCode >= 400 THEN 1 ELSE 0 END) " +
           "FROM ApiRequestLog l LEFT JOIN l.user u " +
           "WHERE l.createdAt >= :since GROUP BY COALESCE(u.username, 'API Key / Anonymous') ORDER BY COUNT(l) DESC")
    List<Object[]> countGroupedByUser(@Param("since") LocalDateTime since);

    @Query("SELECT l FROM ApiRequestLog l WHERE l.createdAt >= :since ORDER BY l.createdAt ASC")
    List<ApiRequestLog> findAllSinceOrderByCreatedAtAsc(@Param("since") LocalDateTime since);
}
