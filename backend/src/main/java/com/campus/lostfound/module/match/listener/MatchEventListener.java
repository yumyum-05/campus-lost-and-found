package com.campus.lostfound.module.match.listener;

import com.campus.lostfound.common.event.ItemPublishedEvent;
import com.campus.lostfound.module.match.service.MatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MatchEventListener {

    private final MatchService matchService;

    @Async
    @EventListener
    public void onItemPublished(ItemPublishedEvent event) {
        int matched = matchService.matchForItem(event.getItemId());
        log.info("[MatchEngine] 新帖 itemId={} 异步撮合完成，新增匹配 {} 条", event.getItemId(), matched);
    }
}
