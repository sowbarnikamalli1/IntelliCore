package com.intellicore.repository;

import com.intellicore.entity.SecurityEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SecurityEventRepository extends JpaRepository<SecurityEvent, Long>, JpaSpecificationExecutor<SecurityEvent> {

    @Override
    Page<SecurityEvent> findAll(Specification<SecurityEvent> spec, Pageable pageable);

    List<SecurityEvent> findTop10ByOrderByCreatedAtDesc();

    long countByStatus(SecurityEvent.EventStatus status);

    long countBySeverity(SecurityEvent.Severity severity);

    long countByEventTypeAndSourceIpAndCreatedAtAfter(
            SecurityEvent.EventType eventType, String sourceIp, LocalDateTime after);

    long countByEventTypeAndUsernameAndCreatedAtAfter(
            SecurityEvent.EventType eventType, String username, LocalDateTime after);

    @Query("SELECT e.eventType, COUNT(e) FROM SecurityEvent e GROUP BY e.eventType ORDER BY COUNT(e) DESC")
    List<Object[]> countGroupedByType();

    @Query("SELECT e.severity, COUNT(e) FROM SecurityEvent e GROUP BY e.severity")
    List<Object[]> countGroupedBySeverity();

    @Query("SELECT COUNT(e) FROM SecurityEvent e WHERE e.createdAt >= :since")
    long countSince(@Param("since") LocalDateTime since);
}
