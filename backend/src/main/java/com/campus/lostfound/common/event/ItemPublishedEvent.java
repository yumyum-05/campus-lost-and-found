package com.campus.lostfound.common.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 跨模块解耦事件：
 * 成员 B 在发布新失物/招领帖子后发出此事件，
 * 成员 C 的 MatchEventListener 异步监听并执行智能撮合算法。
 */
@Getter
@AllArgsConstructor
public class ItemPublishedEvent {
    private final Long itemId;
    private final Long userId;
    private final String type;
    private final String category;
    private final String campusZone;
    private final String title;
}
