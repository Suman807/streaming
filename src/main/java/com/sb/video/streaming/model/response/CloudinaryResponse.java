package com.sb.video.streaming.model.response;

import lombok.Builder;

@Builder
public record CloudinaryResponse(
        String secureUrl,
        String publicId,
        String assetId,
        String status
) {

}
