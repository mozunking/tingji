package com.aigo.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 本地规则式摘要：不联网、不依赖大模型，从逐字稿里抽关键句/待办/关键词 */
public class Summarizer {
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "的", "了", "是", "在", "和", "我们", "你", "他", "她", "它", "这", "那", "有", "就", "不", "也", "都",
            "说", "然后", "呢", "啊", "嗯", "哦", "吧", "吗", "呀", "我", "你们", "他们", "一个", "可以", "但是", "所以",
            "因为", "如果", "而且", "还是", "就是", "这个", "那个", "没有", "什么", "怎么", "这样", "那样", "一个", "一下"));

    private static final String[] TODO_WORDS = {
            "要", "需要", "安排", "负责", "记得", "确认", "准备", "提交", "联系", "截止", "明天", "下周", "之前",
            "尽快", "完成", "跟进", "提醒", "商量", "讨论", "决定"};

    public static String summarize(String text) {
        if (text == null) return "";
        text = text.trim();
        if (text.length() < 8) return "";

        String[] raw = text.split("[。！？!?；;\\n]+");
        List<String> sentences = new ArrayList<>();
        for (String s : raw) {
            s = s.trim();
            if (s.length() >= 4) sentences.add(s);
        }
        if (sentences.isEmpty()) return "";

        Map<String, Integer> freq = new HashMap<>();
        List<List<String>> sentTokens = new ArrayList<>();
        for (String s : sentences) {
            List<String> toks = tokens(s);
            sentTokens.add(toks);
            for (String t : toks) freq.put(t, freq.getOrDefault(t, 0) + 1);
        }

        int n = sentences.size();
        int k = Math.max(2, Math.min(6, (int) Math.ceil(n * 0.4)));
        if (k >= n) k = n;

        double[] score = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (String t : sentTokens.get(i)) sum += freq.getOrDefault(t, 0);
            score[i] = sum / Math.sqrt(Math.max(sentTokens.get(i).size(), 1));
        }

        boolean[] picked = new boolean[n];
        for (int c = 0; c < k; c++) {
            int best = -1;
            for (int i = 0; i < n; i++) {
                if (!picked[i] && (best < 0 || score[i] > score[best])) best = i;
            }
            if (best < 0) break;
            picked[best] = true;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("摘要\n");
        for (int i = 0; i < n; i++) if (picked[i]) sb.append("• ").append(sentences.get(i)).append("\n");

        List<String> todos = new ArrayList<>();
        for (String s : sentences) {
            for (String w : TODO_WORDS) {
                if (s.contains(w)) {
                    todos.add(s);
                    break;
                }
            }
            if (todos.size() >= 5) break;
        }
        sb.append("\n待办\n");
        if (todos.isEmpty()) sb.append("• （没有识别到明确待办）\n");
        else for (String t : todos) sb.append("• ").append(t).append("\n");

        List<Map.Entry<String, Integer>> kws = new ArrayList<>(freq.entrySet());
        kws.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder kw = new StringBuilder();
        int c = 0;
        for (Map.Entry<String, Integer> e : kws) {
            String w = e.getKey();
            if (w.length() < 2 || STOP.contains(w)) continue;
            if (kw.length() > 0) kw.append("、");
            kw.append(w);
            if (++c >= 8) break;
        }
        if (kw.length() > 0) sb.append("\n关键词\n").append(kw).append("\n");
        return sb.toString();
    }

    private static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder zh = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                zh.append(ch);
            } else {
                addTokens(out, zh.toString());
                zh.setLength(0);
            }
        }
        addTokens(out, zh.toString());
        return out;
    }

    private static void addTokens(List<String> out, String w) {
        if (w.isEmpty()) return;
        if (w.length() <= 3) {
            if (w.length() >= 2 && !STOP.contains(w)) out.add(w);
            return;
        }
        for (int i = 0; i < w.length() - 1; i++) {
            String g = w.substring(i, i + 2);
            if (!STOP.contains(g)) out.add(g);
        }
    }
}
