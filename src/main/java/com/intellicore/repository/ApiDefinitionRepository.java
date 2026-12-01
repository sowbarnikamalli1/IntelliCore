package com.intellicore.repository;

import com.intellicore.entity.ApiDefinition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiDefinitionRepository extends JpaRepository<ApiDefinition, Long>, JpaSpecificationExecutor<ApiDefinition> {

    @EntityGraph(attributePaths = "createdBy")
    Optional<ApiDefinition> findByName(String name);

    boolean existsByName(String name);

    long countByActiveTrue();

    @Override
    @EntityGraph(attributePaths = "createdBy")
    List<ApiDefinition> findAll();

    @Override
    @EntityGraph(attributePaths = "createdBy")
    Page<ApiDefinition> findAll(Specification<ApiDefinition> spec, Pageable pageable);
}
