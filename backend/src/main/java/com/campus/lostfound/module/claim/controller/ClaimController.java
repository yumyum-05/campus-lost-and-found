package com.campus.lostfound.module.claim.controller;

import com.campus.lostfound.common.Result;
import com.campus.lostfound.module.claim.entity.ClaimRecord;
import com.campus.lostfound.module.claim.service.ClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "防冒领认领核验")
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    @Operation(summary = "提交特征核验认领申请")
    @PostMapping
    public Result<ClaimRecord> submit(@Valid @RequestBody SubmitClaimReq req, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return Result.ok(claimService.submitClaim(req.getItemId(), userId, req.getAnswerText()));
    }

    @Operation(summary = "查询我提交的认领申请进度（审核通过后解锁联系方式）")
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return Result.ok(claimService.myClaims(userId));
    }

    @Operation(summary = "拾主查询收到的待核验认领申请")
    @GetMapping("/received")
    public Result<List<Map<String, Object>>> received(Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return Result.ok(claimService.receivedClaims(userId));
    }

    @Operation(summary = "拾主审核认领申请（通过/驳回）")
    @PostMapping("/{claimId}/review")
    public Result<Void> review(@PathVariable Long claimId,
                               @Valid @RequestBody ReviewReq req,
                               Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        claimService.reviewClaim(claimId, userId, Boolean.TRUE.equals(req.getApprove()), req.getRemark());
        return Result.ok();
    }

    @Data
    public static class SubmitClaimReq {
        @NotNull(message = "物品ID不能为空")
        private Long itemId;
        @NotBlank(message = "请填写特征核验答案")
        private String answerText;
    }

    @Data
    public static class ReviewReq {
        @NotNull(message = "审核结果不能为空")
        private Boolean approve;
        private String remark;
    }
}
