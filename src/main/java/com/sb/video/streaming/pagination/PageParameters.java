package com.sb.video.streaming.pagination;

import io.swagger.v3.oas.annotations.media.Schema;

public record PageParameters(
        @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20",
                description = "Items per page. Supply this parameter to opt into pagination.")
        String pageSize,
        @Schema(description = "Continuation token from the preceding page. Omit it for the first page.")
        String pageToken
) {
    public boolean requested() {
        return pageSize != null || pageToken != null;
    }
}
