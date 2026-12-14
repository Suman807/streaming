package com.sb.video.streaming.model;

import jakarta.persistence.Embeddable;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CloudinaryAsset {
    private String publicId;
    private String assetId;
    private String secureUrl;
}
