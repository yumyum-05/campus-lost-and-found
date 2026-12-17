package com.campus.lostfound.module.match.controller;

import com.campus.lostfound.common.Result;
import com.campus.lostfound.module.match.service.MatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "智能撮合匹配中心")
@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @Operation(summary = "获取智能匹配列表（scope=mine 仅看与我相关，scope=all 看全校撮合）")
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> list(
            @RequestParam(defaultValue = "all") String scope,
            Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return Result.ok(matchService.listActive(userId, "all".equalsIgnoreCase(scope)));
    }

    @Operation(summary = "手动触发一次全校智能匹配扫描")
    @PostMapping("/scan")
    public Result<Map<String, Object>> scan() {
        int count = matchService.scanAll();
        return Result.ok(Map.of("newMatches", count));
    }

    @Operation(summary = "忽略某条匹配推荐")
    @PatchMapping("/{id}/dismiss")
    public Result<Void> dismiss(@PathVariable Long id) {
        matchService.dismiss(id);
        return Result.ok();
    }
}
