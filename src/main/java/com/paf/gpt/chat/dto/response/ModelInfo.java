package com.paf.gpt.chat.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModelInfo {

    private String name;
    private String displayName;
    private boolean supportsVision;
    private String description;
}
