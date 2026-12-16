package com.sb.video.streaming.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record UserPage(
        List<UserDTO> items,
        @JsonInclude(JsonInclude.Include.ALWAYS)
        @Schema(nullable = true, description = "Token for the next page. Null on the last page.")
        String nextPageToken
) {}
