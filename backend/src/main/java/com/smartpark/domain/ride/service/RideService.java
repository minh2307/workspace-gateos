package com.smartpark.domain.ride.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.park.entity.Zone;
import com.smartpark.domain.park.repository.ZoneRepository;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ride.entity.RideSchedule;
import com.smartpark.domain.ride.repository.RideRepository;
import com.smartpark.domain.ride.repository.RideScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RideService {

    private final RideRepository rideRepository;
    private final RideScheduleRepository scheduleRepository;
    private final ZoneRepository zoneRepository;

    @Transactional(readOnly = true)
    public Page<Ride> findAll(Pageable pageable) {
        return rideRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Ride findById(Long id) {
        return rideRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Trò chơi không tồn tại: " + id));
    }

    @Transactional
    public Ride create(Long zoneId, Ride ride) {
        Zone zone = zoneRepository.findById(zoneId)
                .orElseThrow(() -> new BusinessException("Khu vực không tồn tại: " + zoneId));
        if (rideRepository.existsByCode(ride.getCode())) {
            throw new BusinessException("Mã trò chơi '" + ride.getCode() + "' đã tồn tại.");
        }
        ride.setZone(zone);
        return rideRepository.save(ride);
    }

    @Transactional
    public Ride updateStatus(Long id, Ride.RideStatus status) {
        Ride ride = findById(id);
        ride.setStatus(status);
        return rideRepository.save(ride);
    }

    @Transactional(readOnly = true)
    public List<RideSchedule> getSchedules(Long rideId) {
        findById(rideId); // validates existence
        return scheduleRepository.findByRideIdAndShiftDate(rideId, null);
    }

    @Transactional
    public RideSchedule createSchedule(Long rideId, RideSchedule schedule) {
        Ride ride = findById(rideId);
        schedule.setRide(ride);
        return scheduleRepository.save(schedule);
    }
}
