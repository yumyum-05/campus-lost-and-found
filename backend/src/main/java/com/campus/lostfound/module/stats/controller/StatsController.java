package com.campus.lostfound.module.stats.controller;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.annotation.ExcelProperty;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.lostfound.common.Result;
import com.campus.lostfound.module.admin.entity.AuditRecord;
import com.campus.lostfound.module.admin.mapper.AuditRecordMapper;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "数据统计大屏与Excel导出")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final LostFoundItemMapper itemMapper;
    private final AuditRecordMapper auditMapper;

    @Operation(summary = "首页与大屏核心指标概览")
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        List<LostFoundItem> all = itemMapper.selectList(null);
        long total = all.size();
        long resolved = all.stream().filter(i -> "RESOLVED".equals(i.getStatus())).count();
        long open = total - resolved;
        double recoveryRate = total == 0 ? 0.0 : Math.round((resolved * 1000.0) / total) / 10.0;
        long pendingAudits = auditMapper.selectCount(
                new LambdaQueryWrapper<AuditRecord>().eq(AuditRecord::getStatus, "PENDING"));

        Map<String, Long> zoneDist = all.stream()
                .collect(Collectors.groupingBy(LostFoundItem::getCampusZone, Collectors.counting()));
        Map<String, Long> catDist = all.stream()
                .collect(Collectors.groupingBy(LostFoundItem::getCategory, Collectors.counting()));

        String topZone = zoneDist.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("中心图书馆");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalCount", total);
        data.put("resolvedCount", resolved);
        data.put("openCount", open);
        data.put("recoveryRate", recoveryRate);
        data.put("pendingAudits", pendingAudits);
        data.put("topZone", topZone);
        data.put("zoneDistribution", zoneDist);
        data.put("categoryDistribution", catDist);
        return Result.ok(data);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "近 7 天发布与找回趋势（供 ECharts 折线图）")
    @GetMapping("/trend")
    public Result<Map<String, Object>> trend() {
        List<LostFoundItem> all = itemMapper.selectList(null);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<String> dates = new ArrayList<>();
        List<Long> lostCounts = new ArrayList<>();
        List<Long> foundCounts = new ArrayList<>();
        List<Long> resolvedCounts = new ArrayList<>();

        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            dates.add(d.format(fmt));
            lostCounts.add(all.stream().filter(it -> "LOST".equals(it.getType()) && it.getCreatedAt() != null && it.getCreatedAt().toLocalDate().equals(d)).count());
            foundCounts.add(all.stream().filter(it -> "FOUND".equals(it.getType()) && it.getCreatedAt() != null && it.getCreatedAt().toLocalDate().equals(d)).count());
            resolvedCounts.add(all.stream().filter(it -> "RESOLVED".equals(it.getStatus()) && it.getUpdatedAt() != null && it.getUpdatedAt().toLocalDate().equals(d)).count());
        }
        return Result.ok(Map.of(
                "dates", dates,
                "lostCounts", lostCounts,
                "foundCounts", foundCounts,
                "resolvedCounts", resolvedCounts
        ));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "EasyExcel 一键导出校园失物招领汇总报表 (.xlsx)")
    @GetMapping("/export")
    public void exportExcel(HttpServletResponse response) throws IOException {
        List<LostFoundItem> all = itemMapper.selectList(
                new LambdaQueryWrapper<LostFoundItem>().orderByDesc(LostFoundItem::getCreatedAt));
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        List<ItemExportRow> rows = all.stream().map(it -> {
            ItemExportRow r = new ItemExportRow();
            r.setId(it.getId());
            r.setType("FOUND".equals(it.getType()) ? "失物招领" : "寻物启事");
            r.setTitle(it.getTitle());
            r.setCategory(it.getCategory());
            r.setCampusZone(it.getCampusZone());
            r.setExactLocation(it.getExactLocation());
            r.setStatus(switch (it.getStatus()) {
                case "RESOLVED" -> "已找回";
                case "CLAIMING" -> "核验中";
                default -> "进行中";
            });
            r.setCreatedAt(it.getCreatedAt() != null ? it.getCreatedAt().format(dtf) : "");
            return r;
        }).toList();

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("校园失物招领汇总报表", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

        EasyExcel.write(response.getOutputStream(), ItemExportRow.class)
                .sheet("失物招领台账")
                .doWrite(rows);
    }

    @Data
    public static class ItemExportRow {
        @ExcelProperty("编号")
        private Long id;
        @ExcelProperty("类型")
        private String type;
        @ExcelProperty("物品标题")
        private String title;
        @ExcelProperty("物品分类")
        private String category;
        @ExcelProperty("校园区域")
        private String campusZone;
        @ExcelProperty("具体位置")
        private String exactLocation;
        @ExcelProperty("当前状态")
        private String status;
        @ExcelProperty("发布时间")
        private String createdAt;
    }
}
