package com.smartpark.domain.membership.dto;

import com.smartpark.domain.membership.entity.Membership;
import com.smartpark.domain.membership.entity.PointHistory;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class MembershipDto {
    private MembershipDto() {}
    public record Response(String membershipCode, String tier, Long points, LocalDate joinDate,
                           LocalDate expirationDate, Membership.MembershipStatus status) {
        public static Response from(Membership m) { return new Response(m.getMembershipCode(), m.getTier().getName(),
                m.getPoints(), m.getJoinDate(), m.getExpirationDate(), m.getStatus()); }
    }
    public record HistoryResponse(Long pointsEarned, Long pointsRedeemed, String reason, LocalDateTime createdAt) {
        public static HistoryResponse from(PointHistory p) { return new HistoryResponse(p.getPointsEarned(),
                p.getPointsRedeemed(), p.getReason(), p.getCreatedAt()); }
    }
}
