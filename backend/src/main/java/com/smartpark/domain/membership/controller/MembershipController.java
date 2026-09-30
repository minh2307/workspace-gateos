package com.smartpark.domain.membership.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.membership.entity.Membership;
import com.smartpark.domain.membership.entity.PointHistory;
import com.smartpark.domain.membership.service.MembershipService;
import com.smartpark.domain.membership.dto.MembershipDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/memberships")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService membershipService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<ApiResponse<Page<MembershipDto.Response>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(membershipService.findAll(pageable).map(MembershipDto.Response::from)));
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<ApiResponse<MembershipDto.Response>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(MembershipDto.Response.from(membershipService.findById(id))));
    }

    @PatchMapping("/{id}/tier")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<MembershipDto.Response>> updateTier(@PathVariable Long id, @RequestParam Long tierId) {
        return ResponseEntity.ok(ApiResponse.success(MembershipDto.Response.from(membershipService.updateTier(id, tierId))));
    }

    @GetMapping("/{id}/history")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<ApiResponse<List<MembershipDto.HistoryResponse>>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(membershipService.getHistory(id).stream().map(MembershipDto.HistoryResponse::from).toList()));
    }
}
