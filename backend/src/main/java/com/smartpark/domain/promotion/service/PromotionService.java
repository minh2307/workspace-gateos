package com.smartpark.domain.promotion.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.promotion.entity.Promotion;
import com.smartpark.domain.promotion.entity.Coupon;
import com.smartpark.domain.promotion.repository.PromotionRepository;
import com.smartpark.domain.promotion.repository.CouponRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromotionService {

    private final PromotionRepository promotionRepository;
    private final CouponRepository couponRepository;

    @Transactional(readOnly = true)
    public Page<Promotion> findAllPromotions(Pageable pageable) {
        return promotionRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Promotion findPromotionById(Long id) {
        return promotionRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Khuyến mãi không tồn tại: " + id));
    }

    @Transactional
    public Promotion createPromotion(Promotion promotion) {
        return promotionRepository.save(promotion);
    }

    @Transactional(readOnly = true)
    public Page<Coupon> findAllCoupons(Pageable pageable) {
        return couponRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Coupon findCouponByCode(String code) {
        return couponRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException("Mã giảm giá không tồn tại: " + code));
    }

    @Transactional
    public Coupon createCoupon(Long promotionId, Coupon coupon) {
        Promotion promotion = findPromotionById(promotionId);
        if (couponRepository.existsByCode(coupon.getCode())) {
            throw new BusinessException("Mã giảm giá '" + coupon.getCode() + "' đã tồn tại.");
        }
        coupon.setPromotion(promotion);
        return couponRepository.save(coupon);
    }
}
