package com.paf.gpt.chat.service;

import com.paf.gpt.chat.dto.response.ModelInfo;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VllmModelService {

    private static final List<ModelInfo> AVAILABLE_MODELS = List.of(
            ModelInfo.builder()
                    .name("qwen")
                    .displayName("Qwen")
                    .supportsVision(false)
                    .description("")
                    .build()
    );

    public List<ModelInfo> getAvailableModels() {
        return AVAILABLE_MODELS;
    }

    public boolean supportsVision(String modelName) {
        return AVAILABLE_MODELS.stream()
                .anyMatch(m -> m.getName().equals(modelName) && m.isSupportsVision());
    }
}
