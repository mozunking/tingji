package com.aigo.app;

import android.content.Context;

import com.google.mediapipe.tasks.genai.llminference.LlmInference;

import java.io.File;

/** 本地大模型（MediaPipe LLM + Qwen3-4B Instruct）封装：全部离线推理 */
public class LlmSummary {
    private static volatile LlmInference inference;

    public static File modelFile(Context c) {
        File d = new File(c.getFilesDir(), "llm");
        if (!d.exists()) d.mkdirs();
        return new File(d, "qwen3-4b.litertlm");
    }

    public static boolean ready(Context c) {
        return modelFile(c).length() > 1500L * 1024 * 1024;
    }

    public static synchronized void init(Context c) {
        if (inference != null) return;
        LlmInference.LlmInferenceOptions opts = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile(c).getAbsolutePath())
                .setMaxTokens(800)
                .setMaxTopK(40)
                .build();
        inference = LlmInference.createFromOptions(c, opts);
    }

    public static synchronized void free() {
        if (inference != null) {
            try {
                inference.close();
            } catch (Throwable ignored) {
            }
            inference = null;
        }
    }

    public static String summarize(Context c, String transcript) {
        init(c);
        StringBuilder out = new StringBuilder();
        // 4B 模型上下文 2048，中文按段压缩后再合并
        int step = 1200;
        int n = transcript.length();
        if (n <= step) {
            return clean(gen("你是会议纪要助手。根据下面的中文会议逐字稿，输出要点式纪要：主题、关键结论、待办事项（如有）。要求简洁、不编造、只用稿件信息。\n\n逐字稿：\n" + transcript + "\n\n纪要："));
        }
        int part = 0;
        for (int i = 0; i < n; i += step) {
            part++;
            String chunk = transcript.substring(i, Math.min(n, i + step));
            String mid = clean(gen("请从下面这段中文会议记录中提炼 2-4 条要点，直接输出要点，不要解释。\n\n记录：\n" + chunk + "\n\n要点："));
            if (!mid.isEmpty()) out.append("第").append(part).append("段：").append(mid).append("\n");
        }
        String merged = out.toString().trim();
        if (merged.length() > 1600) merged = merged.substring(0, 1600);
        String finalText = clean(gen("下面是一段会议按段整理出的要点，请合并成一份通顺的中文会议纪要，保留主题、关键结论、待办事项。不要编造。\n\n" + merged + "\n\n纪要："));
        return finalText.isEmpty() ? merged : finalText;
    }

    private static String gen(String prompt) {
        try {
            return inference.generateResponse(prompt);
        } catch (Throwable e) {
            return "";
        }
    }

    private static String clean(String s) {
        if (s == null) return "";
        s = s.trim();
        if (s.startsWith("纪要：")) s = s.substring(3).trim();
        return s;
    }
}
