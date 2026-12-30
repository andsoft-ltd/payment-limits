package com.dj.limits.controller;

import com.dj.limits.dto.ApiResponse;
import com.dj.limits.dto.LimitResponse;
import com.dj.limits.dto.SetLimitRequest;
import com.dj.limits.service.LimitService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/limits")
@RequiredArgsConstructor
public class LimitController {

    private final LimitService service;

    @PutMapping("/{accountId}")
    public ApiResponse<LimitResponse> setLimit(@PathVariable UUID accountId,
                                               @Valid @RequestBody SetLimitRequest request) {
        return ApiResponse.of(service.setLimit(accountId, request.dailyLimit()));
    }

    @GetMapping("/{accountId}")
    public ApiResponse<LimitResponse> getLimit(@PathVariable UUID accountId) {
        return ApiResponse.of(service.getLimit(accountId));
    }
}
