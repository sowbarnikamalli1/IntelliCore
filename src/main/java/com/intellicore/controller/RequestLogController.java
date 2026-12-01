package com.intellicore.controller;

import com.intellicore.dto.response.ApiRequestLogResponse;
import com.intellicore.service.RequestLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/request-logs")
@RequiredArgsConstructor
@Tag(name = "Request Monitoring", description = "Inspect and filter API gateway request history")
public class RequestLogController {

    private final RequestLogService requestLogService;

    @GetMapping
    @Operation(summary = "Get paginated and filtered API gateway request logs")
    public ResponseEntity<Page<ApiRequestLogResponse>> getRequestLogs(
            @RequestParam(required = false) Long apiId,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) Integer statusCode,
            @RequestParam(required = false) String statusGroup,
            @RequestParam(required = false) Boolean suspicious,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(requestLogService.getRequestLogs(
                apiId, method, statusCode, statusGroup, suspicious, startDate, endDate, search, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single request log detail")
    public ResponseEntity<ApiRequestLogResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(requestLogService.getById(id));
    }
}
