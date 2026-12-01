package com.intellicore.repository;

import com.intellicore.entity.ApiKey;
import com.intellicore.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    @EntityGraph(attributePaths = {"owner", "apiDefinition"})
    Optional<ApiKey> findByKeyHash(String keyHash);

    List<ApiKey> findByOwner(User owner);

    @EntityGraph(attributePaths = {"owner", "apiDefinition"})
    List<ApiKey> findByOwnerOrderByCreatedAtDesc(User owner);

    @EntityGraph(attributePaths = {"owner", "apiDefinition"})
    List<ApiKey> findAllByOrderByCreatedAtDesc();

    long countByActiveTrue();
}
