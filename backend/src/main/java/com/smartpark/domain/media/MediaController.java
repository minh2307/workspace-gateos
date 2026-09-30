package com.smartpark.domain.media;

import com.smartpark.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MediaController {
    private final MediaService mediaService;

    @PostMapping(value = "/api/v1/admin/media/parks/{parkId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, String>> uploadParkImage(@PathVariable Long parkId,
                                                            @RequestPart("file") MultipartFile file,
                                                            @RequestParam(required = false) String altText) {
        return ApiResponse.success(Map.of("imageUrl", mediaService.uploadParkImage(parkId, file, altText)));
    }

    @DeleteMapping("/api/v1/admin/media/parks/{parkId}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> clearParkImage(@PathVariable Long parkId) {
        mediaService.clearParkImage(parkId);
        return ApiResponse.success(null);
    }

    @PostMapping(value = "/api/v1/admin/media/rides/{rideId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, String>> uploadRideImage(@PathVariable Long rideId,
                                                            @RequestPart("file") MultipartFile file,
                                                            @RequestParam(required = false) String altText) {
        return ApiResponse.success(Map.of("imageUrl", mediaService.uploadRideImage(rideId, file, altText)));
    }

    @DeleteMapping("/api/v1/admin/media/rides/{rideId}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> clearRideImage(@PathVariable Long rideId) {
        mediaService.clearRideImage(rideId);
        return ApiResponse.success(null);
    }

    @GetMapping("/api/v1/media/{filename}")
    public ResponseEntity<Resource> media(@PathVariable String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mediaService.contentType(filename)))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .body(mediaService.load(filename));
    }
}
