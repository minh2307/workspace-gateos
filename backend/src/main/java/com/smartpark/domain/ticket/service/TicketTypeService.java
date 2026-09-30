package com.smartpark.domain.ticket.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.repository.ParkRepository;
import com.smartpark.domain.ticket.dto.TicketTypeRequest;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketTypeService {
    private final TicketTypeRepository ticketTypeRepository;
    private final ParkRepository parkRepository;

    @Transactional(readOnly = true)
    public List<TicketType> findAll() {
        return ticketTypeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public TicketType findById(Long id) {
        return ticketTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TicketType", id));
    }

    @Transactional
    public TicketType create(TicketTypeRequest request) {
        Park park = parkRepository.findById(request.parkId())
                .orElseThrow(() -> new ResourceNotFoundException("Park", request.parkId()));
        TicketType ticketType = TicketType.builder()
                .park(park)
                .name(request.name().trim())
                .description(request.description())
                .standardPrice(request.standardPrice())
                .type(request.type())
                .totalQuantity(request.totalQuantity())
                .availableQuantity(request.availableQuantity() == null ? request.totalQuantity() : request.availableQuantity())
                .status(request.status() == null ? TicketType.TicketTypeStatus.ACTIVE : request.status())
                .build();
        validateInventory(ticketType);
        return ticketTypeRepository.save(ticketType);
    }

    @Transactional
    public TicketType update(Long id, TicketTypeRequest request) {
        TicketType existing = findById(id);
        Park park = parkRepository.findById(request.parkId())
                .orElseThrow(() -> new ResourceNotFoundException("Park", request.parkId()));
        existing.setPark(park);
        existing.setName(request.name().trim());
        existing.setDescription(request.description());
        existing.setStandardPrice(request.standardPrice());
        existing.setType(request.type());
        existing.setTotalQuantity(request.totalQuantity());
        existing.setAvailableQuantity(request.availableQuantity() == null ? request.totalQuantity() : request.availableQuantity());
        existing.setStatus(request.status() == null ? TicketType.TicketTypeStatus.ACTIVE : request.status());
        validateInventory(existing);
        return ticketTypeRepository.save(existing);
    }

    @Transactional
    public TicketType deactivate(Long id) {
        TicketType existing = findById(id);
        existing.setStatus(TicketType.TicketTypeStatus.INACTIVE);
        return ticketTypeRepository.save(existing);
    }

    private void validateInventory(TicketType ticketType) {
        if (ticketType.getTotalQuantity() == null || ticketType.getTotalQuantity() < 0) {
            throw new BusinessException("Tổng số vé không hợp lệ.");
        }
        if (ticketType.getAvailableQuantity() == null || ticketType.getAvailableQuantity() < 0) {
            throw new BusinessException("Số vé còn lại không hợp lệ.");
        }
        if (ticketType.getAvailableQuantity() > ticketType.getTotalQuantity()) {
            throw new BusinessException("Số vé còn lại không được vượt quá tổng số vé.");
        }
    }
}
