package com.intellicore.controller;

import com.intellicore.dto.request.ApiDefinitionRequest;
import com.intellicore.dto.response.ApiDefinitionResponse;
import com.intellicore.service.ApiDefinitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * API Definition CRUD & registry endpoints.
 */
@RestController
@RequestMapping("/api/apis")
@RequiredArgsConstructor
@Tag(name = "API Registry", description = "Register, configure, search, and manage APIs")
public class ApiDefinitionController {

    private final ApiDefinitionService apiDefinitionService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Register a new API definition")
    public ResponseEntity<ApiDefinitionResponse> create(
            @Valid @RequestBody ApiDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(apiDefinitionService.create(request));
    }

    @GetMapping
    @Operation(summary = "Search and paginate registered APIs")
    public ResponseEntity<Page<ApiDefinitionResponse>> listPaged(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String version,
            @RequestParam(required = false) String method,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(apiDefinitionService.findFiltered(search, active, version, method, page, size));
    }

    @GetMapping("/all")
    @Operation(summary = "List all registered APIs without pagination")
    public ResponseEntity<List<ApiDefinitionResponse>> listAll() {
        return ResponseEntity.ok(apiDefinitionService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get API details by ID")
    public ResponseEntity<ApiDefinitionResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(apiDefinitionService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Update an API definition")
    public ResponseEntity<ApiDefinitionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDefinitionRequest request) {
        return ResponseEntity.ok(apiDefinitionService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete an API definition (Admin only)")
    public ResponseEntity<Map<String, String>> delete(@PathVariable Long id) {
        apiDefinitionService.delete(id);
        return ResponseEntity.ok(Map.of("message", "API deleted successfully"));
    }
}
