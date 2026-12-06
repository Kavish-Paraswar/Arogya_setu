package com.arogya.rural.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AiExplainRequest {

    @NotNull
    @Pattern(regexp = "record|prescription")
    private String kind;

    @NotNull
    @Positive
    private Long id;

    @Pattern(regexp = "en|hi|mr")
    private String language = "en";
}
