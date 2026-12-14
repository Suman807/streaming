package com.sb.video.streaming.services;

import java.util.List;

public interface CloudinaryAsyncService {
    void deleteVideosAsync(List<String> publicIds);
}
