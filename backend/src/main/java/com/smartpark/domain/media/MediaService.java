package com.smartpark.domain.media;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.repository.ParkRepository;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ride.repository.RideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MediaService {
    private static final long MAX_IMAGE_SIZE = 3 * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ParkRepository parkRepository;
    private final RideRepository rideRepository;

    @Value("${app.media.upload-dir:uploads}")
    private String uploadDir;

    @Transactional
    public String uploadParkImage(Long parkId, MultipartFile file, String altText) {
        Park park = parkRepository.findById(parkId).orElseThrow(() -> new ResourceNotFoundException("Park", parkId));
        String url = storeImage(file, "park-" + parkId);
        park.setImageUrl(url);
        park.setImageAlt(cleanAlt(altText, park.getName()));
        return url;
    }

    @Transactional
    public String uploadRideImage(Long rideId, MultipartFile file, String altText) {
        Ride ride = rideRepository.findById(rideId).orElseThrow(() -> new ResourceNotFoundException("Ride", rideId));
        String url = storeImage(file, "ride-" + rideId);
        ride.setImageUrl(url);
        ride.setImageAlt(cleanAlt(altText, ride.getName()));
        return url;
    }

    @Transactional
    public void clearParkImage(Long parkId) {
        Park park = parkRepository.findById(parkId).orElseThrow(() -> new ResourceNotFoundException("Park", parkId));
        park.setImageUrl(null);
        park.setImageAlt(null);
    }

    @Transactional
    public void clearRideImage(Long rideId) {
        Ride ride = rideRepository.findById(rideId).orElseThrow(() -> new ResourceNotFoundException("Ride", rideId));
        ride.setImageUrl(null);
        ride.setImageAlt(null);
    }

    public Resource load(String filename) {
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new BusinessException("Tên file media không hợp lệ.");
        }
        try {
            Path root = Path.of(uploadDir).toAbsolutePath().normalize();
            Path file = root.resolve(filename).normalize();
            if (!file.startsWith(root) || !Files.exists(file)) {
                throw new ResourceNotFoundException("Media", filename);
            }
            return new UrlResource(file.toUri());
        } catch (MalformedURLException exception) {
            throw new ResourceNotFoundException("Media", filename);
        }
    }

    public String contentType(String filename) {
        try {
            String detected = Files.probeContentType(Path.of(uploadDir).resolve(filename));
            return detected == null ? "application/octet-stream" : detected;
        } catch (IOException exception) {
            return "application/octet-stream";
        }
    }

    private String storeImage(MultipartFile file, String prefix) {
        if (file == null || file.isEmpty()) throw new BusinessException("Vui lòng chọn ảnh.");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new BusinessException("Ảnh tối đa 3MB.");
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(contentType)) throw new BusinessException("Chỉ hỗ trợ JPG, PNG hoặc WebP.");
        String extension = switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String filename = prefix + "-" + UUID.randomUUID().toString().replace("-", "") + extension;
        try {
            Path root = Path.of(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(root);
            file.transferTo(root.resolve(filename));
            return "/api/v1/media/" + filename;
        } catch (IOException exception) {
            throw new BusinessException("Không thể lưu file media.");
        }
    }

    private String cleanAlt(String altText, String fallback) {
        String value = altText == null || altText.isBlank() ? fallback : altText.trim();
        return value.length() > 200 ? value.substring(0, 200) : value;
    }
}
