package com.smartpark.domain.membership.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.membership.entity.Membership;
import com.smartpark.domain.membership.repository.MembershipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MembershipService {

    private final MembershipRepository membershipRepository;

    @Transactional(readOnly = true)
    public Page<Membership> findAll(Pageable pageable) {
        return membershipRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Membership findById(Long id) {
        return membershipRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Thẻ thành viên không tồn tại: " + id));
    }

    @Transactional
    public Membership updateTier(Long id, Membership.MembershipTier tier) {
        Membership membership = findById(id);
        membership.setTier(tier);
        return membershipRepository.save(membership);
    }
}
