package com.paf.gpt.chat.controller;

import com.paf.gpt.chat.dto.response.ModelInfo;
import com.paf.gpt.chat.service.VllmModelService;
import com.paf.gpt.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/models")
@RequiredArgsConstructor
@Slf4j
public class ModelController {

    private final VllmModelService modelService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ModelInfo>>> getAvailableModels() {
        log.info("GET /api/models");
        List<ModelInfo> models = modelService.getAvailableModels();
        return ResponseEntity.ok(ApiResponse.<List<ModelInfo>>builder()
                .success(true)
                .message("Models retrieved")
                .data(models)
                .build());
    }
}
