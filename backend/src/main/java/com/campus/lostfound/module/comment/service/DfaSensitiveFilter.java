package com.campus.lostfound.module.comment.service;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于前缀树 (Trie) 的 DFA 敏感词过滤器
 */
@Component
public class DfaSensitiveFilter {

    private final Map<Character, Object> root = new HashMap<>();

    public DfaSensitiveFilter() {
        List<String> words = List.of(
                "代考", "办证", "刷单", "赌博", "诈骗", "傻逼", "操你", "滚蛋", "加微转账", "色情", "兼职日结"
        );
        for (String w : words) {
            addWord(w);
        }
    }

    @SuppressWarnings("unchecked")
    private void addWord(String word) {
        Map<Character, Object> node = root;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            node = (Map<Character, Object>) node.computeIfAbsent(c, k -> new HashMap<Character, Object>());
        }
        node.put('\0', Boolean.TRUE);
    }

    @SuppressWarnings("unchecked")
    public String filter(String text) {
        if (text == null || text.isEmpty()) return text;
        StringBuilder sb = new StringBuilder();
        int n = text.length();
        for (int i = 0; i < n; ) {
            Map<Character, Object> node = root;
            int matchEnd = -1;
            for (int j = i; j < n; j++) {
                char c = text.charAt(j);
                Object next = node.get(c);
                if (next == null) break;
                node = (Map<Character, Object>) next;
                if (Boolean.TRUE.equals(node.get('\0'))) {
                    matchEnd = j;
                }
            }
            if (matchEnd != -1) {
                sb.append("*".repeat(matchEnd - i + 1));
                i = matchEnd + 1;
            } else {
                sb.append(text.charAt(i));
                i++;
            }
        }
        return sb.toString();
    }
}
