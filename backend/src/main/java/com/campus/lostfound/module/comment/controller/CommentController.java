package com.campus.lostfound.module.comment.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.Result;
import com.campus.lostfound.module.comment.entity.ItemComment;
import com.campus.lostfound.module.comment.mapper.ItemCommentMapper;
import com.campus.lostfound.module.comment.service.DfaSensitiveFilter;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import com.campus.lostfound.module.notify.service.NotificationService;
import com.campus.lostfound.module.user.entity.SysUser;
import com.campus.lostfound.module.user.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "线索评论与回复")
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final ItemCommentMapper commentMapper;
    private final SysUserMapper userMapper;
    private final LostFoundItemMapper itemMapper;
    private final DfaSensitiveFilter sensitiveFilter;
    private final NotificationService notificationService;

    @Operation(summary = "获取帖子的二级树形线索评论")
    @GetMapping("/item/{itemId}")
    public Result<List<Map<String, Object>>> listByItem(@PathVariable Long itemId) {
        List<ItemComment> all = commentMapper.selectList(
                new LambdaQueryWrapper<ItemComment>()
                        .eq(ItemComment::getItemId, itemId)
                        .orderByAsc(ItemComment::getCreatedAt));
        if (all.isEmpty()) return Result.ok(List.of());

        Set<Long> uids = new HashSet<>();
        for (ItemComment c : all) {
            uids.add(c.getUserId());
            if (c.getReplyToUser() != null) uids.add(c.getReplyToUser());
        }
        Map<Long, SysUser> userMap = userMapper.selectBatchIds(uids).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        Map<Long, Map<String, Object>> rootMap = new LinkedHashMap<>();
        List<Map<String, Object>> roots = new ArrayList<>();

        for (ItemComment c : all) {
            if (c.getParentId() == null || c.getParentId() == 0L) {
                Map<String, Object> node = toVo(c, userMap);
                node.put("replies", new ArrayList<Map<String, Object>>());
                rootMap.put(c.getId(), node);
                roots.add(node);
            }
        }
        for (ItemComment c : all) {
            if (c.getParentId() != null && c.getParentId() != 0L) {
                Map<String, Object> parent = rootMap.get(c.getParentId());
                if (parent != null) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> replies = (List<Map<String, Object>>) parent.get("replies");
                    replies.add(toVo(c, userMap));
                }
            }
        }
        return Result.ok(roots);
    }

    @Operation(summary = "发表线索评论/回复（DFA 敏感词自动过滤）")
    @PostMapping
    public Result<Map<String, Object>> create(@Valid @RequestBody CommentReq req, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        LostFoundItem item = itemMapper.selectById(req.getItemId());
        if (item == null) throw new BizException(404, "帖子不存在");

        String cleaned = sensitiveFilter.filter(req.getContent().trim());
        ItemComment comment = new ItemComment();
        comment.setItemId(req.getItemId());
        comment.setUserId(userId);
        comment.setParentId(req.getParentId() == null ? 0L : req.getParentId());
        comment.setReplyToUser(req.getReplyToUser());
        comment.setContent(cleaned);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);

        SysUser me = userMapper.selectById(userId);
        String senderName = me != null ? me.getUsername() : "有同学";
        if (!Objects.equals(item.getUserId(), userId)) {
            notificationService.send(
                    item.getUserId(),
                    "COMMENT",
                    item.getId(),
                    "收到新线索评论",
                    senderName + " 在「" + item.getTitle() + "」下留言：" + cleaned
            );
        }
        if (req.getReplyToUser() != null && !Objects.equals(req.getReplyToUser(), userId)
                && !Objects.equals(req.getReplyToUser(), item.getUserId())) {
            notificationService.send(
                    req.getReplyToUser(),
                    "COMMENT",
                    item.getId(),
                    "收到评论回复",
                    senderName + " 回复了你：" + cleaned
            );
        }
        return Result.ok(Map.of("id", comment.getId(), "content", cleaned));
    }

    @Operation(summary = "删除自己的评论")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        ItemComment c = commentMapper.selectById(id);
        if (c == null) return Result.ok();
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!Objects.equals(c.getUserId(), userId) && !isAdmin) {
            throw new BizException(403, "只能删除自己的评论");
        }
        commentMapper.deleteById(id);
        return Result.ok();
    }

    private Map<String, Object> toVo(ItemComment c, Map<Long, SysUser> userMap) {
        SysUser u = userMap.get(c.getUserId());
        SysUser replyU = c.getReplyToUser() != null ? userMap.get(c.getReplyToUser()) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("itemId", c.getItemId());
        m.put("userId", c.getUserId());
        m.put("username", u != null ? u.getUsername() : "校园用户");
        m.put("college", u != null ? u.getCollege() : "");
        m.put("parentId", c.getParentId());
        m.put("replyToUser", c.getReplyToUser());
        m.put("replyToName", replyU != null ? replyU.getUsername() : null);
        m.put("content", c.getContent());
        m.put("createdAt", c.getCreatedAt());
        return m;
    }

    @Data
    public static class CommentReq {
        @NotNull(message = "帖子ID不能为空")
        private Long itemId;
        private Long parentId;
        private Long replyToUser;
        @NotBlank(message = "评论内容不能为空")
        private String content;
    }
}
