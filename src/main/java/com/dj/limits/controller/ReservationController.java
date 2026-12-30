package com.dj.limits.controller;

import com.dj.limits.dto.ApiResponse;
import com.dj.limits.dto.ReservationRequest;
import com.dj.limits.dto.ReservationResponse;
import com.dj.limits.service.ReservationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService service;

    @PostMapping
    public ResponseEntity<ApiResponse<ReservationResponse>> reserve(@Valid @RequestBody ReservationRequest request) {
        var result = service.reserve(request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.of(result.reservation()));
    }

    @PostMapping("/{id}/release")
    public ApiResponse<ReservationResponse> release(@PathVariable UUID id) {
        return ApiResponse.of(service.release(id));
    }
}
