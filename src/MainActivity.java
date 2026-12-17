package com.aigo.app;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int SR = 16000;
    private static final int BG = 0xFFFFFFFF;
    private static final int TEXT = 0xFF0F172A;
    private static final int MUTED = 0xFF64748B;
    private static final int BODY = 0xFF334155;
    private static final int PRIMARY = 0xFF3B82F6;
    private static final int PRIMARY_DARK = 0xFF2563EB;
    private static final int CHIP_BG = 0xFFEFF6FF;
    private static final int TRACK = 0xFFF1F5F9;
    private static final int BORDER = 0xFFE2E8F0;
    private static final int REC_A = 0xFF60A5FA;
    private static final int REC_B = 0xFF22D3EE;
    private static final int REC_ON_A = 0xFF2563EB;
    private static final int REC_ON_B = 0xFF1D4ED8;
    private static final String MODEL_URL = "https://hf-mirror.com/litert-community/Qwen3-4B-Instruct-2507/resolve/main/qwen3_4b_instruct_2507_mixed_int4.litertlm";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView status;
    private TextView timer;
    private TextView recBtn;
    private TextView modelChip;
    private TextView tabOriginal;
    private TextView tabAi;
    private TextView content;
    private LinearLayout actions;

    private ByteArrayOutputStream pcm;
    private volatile boolean recording = false;
    private Thread recThread;
    private AudioRecord audioRecord;
    private long recStart = 0;
    private ObjectAnimator pulse;

    private OfflineRecognizer asr;
    private OfflineTts ttsModel;
    private MediaPlayer player;

    private String lastText = "";
    private String lastAi = "";
    private String lastRule = "";
    private boolean tabAiSelected = false;
    private volatile boolean aiBusy = false;
    private volatile boolean modelDownloading = false;
    private volatile boolean modelsLoaded = false;
    private volatile boolean ttsBusy = false;
    private volatile int working = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), dp(14), dp(20), dp(12));

        // 顶栏
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView logo = new TextView(this);
        logo.setText("听记");
        logo.setTextSize(28);
        logo.setTextColor(TEXT);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(logo);
        status = new TextView(this);
        status.setText("本地 AI 录音 · 转写 · 纪要");
        status.setTextSize(12);
        status.setTextColor(MUTED);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(2);
        titles.addView(status, sp);
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView history = chip("历史", CHIP_BG, PRIMARY_DARK);
        history.setOnClickListener(v -> showHistory());
        header.addView(history);
        root.addView(header);

        // 模型状态行
        LinearLayout modelRow = new LinearLayout(this);
        modelRow.setOrientation(LinearLayout.HORIZONTAL);
        modelChip = chip("模型未加载", TRACK, MUTED);
        modelChip.setOnClickListener(v -> {
            if (modelsLoaded) releaseModels();
            else loadModels();
        });
        modelRow.addView(modelChip);
        TextView aiChip = chip("Qwen3-4B", TRACK, MUTED);
        LinearLayout.LayoutParams acp = new LinearLayout.LayoutParams(-2, -2);
        acp.leftMargin = dp(8);
        modelRow.addView(aiChip, acp);
        LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(-1, -2);
        mrp.topMargin = dp(12);
        mrp.bottomMargin = dp(14);
        root.addView(modelRow, mrp);

        // 录音卡片
        LinearLayout recCard = new LinearLayout(this);
        recCard.setOrientation(LinearLayout.VERTICAL);
        recCard.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable recBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFF8FAFF, 0xFFFFFFFF});
        recBg.setCornerRadius(dp(24));
        recBg.setStroke(dp(1), BORDER);
        recCard.setBackground(recBg);
        recCard.setElevation(dp(2));
        recCard.setPadding(dp(18), dp(22), dp(18), dp(18));

        recBtn = new TextView(this);
        recBtn.setText("录音");
        recBtn.setTextSize(21);
        recBtn.setTextColor(Color.WHITE);
        recBtn.setTypeface(Typeface.DEFAULT_BOLD);
        recBtn.setGravity(Gravity.CENTER);
        recBtn.setElevation(dp(6));
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{REC_A, REC_B});
        gd.setShape(GradientDrawable.OVAL);
        recBtn.setBackground(gd);
        recBtn.setOnClickListener(v -> {
            if (recording) stopAndTranscribe();
            else startRecording();
        });
        recCard.addView(recBtn, new LinearLayout.LayoutParams(dp(124), dp(124)));

        timer = new TextView(this);
        timer.setText("00:00");
        timer.setTextSize(44);
        timer.setTextColor(TEXT);
        timer.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        timer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(12);
        recCard.addView(timer, tp);

        TextView hint = new TextView(this);
        hint.setText("点一下开始，再点停止并本机转写");
        hint.setTextSize(12);
        hint.setTextColor(MUTED);
        hint.setGravity(Gravity.CENTER);
        recCard.addView(hint);
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(-1, -2);
        rcp.bottomMargin = dp(10);
        root.addView(recCard, rcp);

        // Tab（分段控件）
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable segBg = new GradientDrawable();
        segBg.setColor(TRACK);
        segBg.setCornerRadius(dp(14));
        seg.setBackground(segBg);
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabOriginal = new TextView(this);
        tabOriginal.setText("原文");
        tabOriginal.setTextSize(14);
        tabOriginal.setGravity(Gravity.CENTER);
        tabOriginal.setTypeface(Typeface.DEFAULT_BOLD);
        tabAi = new TextView(this);
        tabAi.setText("AI 纪要");
        tabAi.setTextSize(14);
        tabAi.setGravity(Gravity.CENTER);
        tabAi.setTypeface(Typeface.DEFAULT_BOLD);
        seg.addView(tabOriginal, new LinearLayout.LayoutParams(0, dp(34), 1f));
        seg.addView(tabAi, new LinearLayout.LayoutParams(0, dp(34), 1f));
        tabOriginal.setOnClickListener(v -> selectTab(false));
        tabAi.setOnClickListener(v -> {
            if (lastText.isEmpty()) {
                toast("先录一段音");
                return;
            }
            if (lastAi.isEmpty() && !LlmSummary.ready(this)) {
                askDownloadModel();
                return;
            }
            if (lastAi.isEmpty() && !aiBusy) startAiSummary();
            selectTab(true);
        });
        LinearLayout.LayoutParams segp = new LinearLayout.LayoutParams(-1, -2);
        segp.topMargin = dp(2);
        segp.bottomMargin = dp(12);
        root.addView(seg, segp);

        // 内容卡片
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFFFFFFFF);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), BORDER);
        card.setBackground(cardBg);
        card.setElevation(dp(1));
        ScrollView scroll = new ScrollView(this);
        scroll.setPadding(dp(18), dp(16), dp(18), dp(16));
        content = new TextView(this);
        content.setTextSize(16);
        content.setTextColor(BODY);
        content.setTextIsSelectable(true);
        content.setLineSpacing(0, 1.5f);
        content.setText("点上面的「录音」开始，停止后自动本机转写。");
        scroll.addView(content);
        card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(card, new LinearLayout.LayoutParams(-1, 0, 1f));

        // 底部操作
        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setVisibility(View.GONE);
        addAction(actions, "复制", v -> copyAll());
        addAction(actions, "保存", v -> saveToDownloads());
        addAction(actions, "朗读", v -> speakAll());
        addAction(actions, "分享", v -> shareAll());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = dp(10);
        root.addView(actions, ap);

        setContentView(root);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!recording) return;
            long s = (System.currentTimeMillis() - recStart) / 1000;
            timer.setText(String.format(Locale.CHINA, "%02d:%02d", s / 60, s % 60));
            ui.postDelayed(this, 250);
        }
    };

    private void startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        if (!modelsLoaded) {
            toast("先点上面的「模型未加载」加载模型");
            return;
        }
        int min = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        try {
            audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SR,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, SR * 2));
        } catch (Throwable t) {
            audioRecord = null;
        }
        if (audioRecord == null || audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            toast("麦克风初始化失败");
            return;
        }
        pcm = new ByteArrayOutputStream();
        recording = true;
        recStart = System.currentTimeMillis();
        audioRecord.startRecording();
        recThread = new Thread(() -> {
            byte[] buf = new byte[3200];
            AudioRecord ar = audioRecord;
            while (recording && ar != null) {
                int n = ar.read(buf, 0, buf.length);
                if (n > 0) pcm.write(buf, 0, n);
            }
        });
        recThread.start();
        recBtn.setText("停止");
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{REC_ON_A, REC_ON_B});
        on.setShape(GradientDrawable.OVAL);
        recBtn.setBackground(on);
        startPulse();
        timer.setText("00:00");
        status.setText("录音中 · 全程离线");
        actions.setVisibility(View.GONE);
        content.setText("正在录音… 停止后自动本机转写。");
        ui.postDelayed(tick, 250);
    }

    private void startPulse() {
        if (pulse != null) pulse.cancel();
        pulse = ObjectAnimator.ofFloat(recBtn, "scaleX", 1f, 1.05f);
        pulse.setDuration(650);
        pulse.setRepeatMode(ObjectAnimator.REVERSE);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) {
            pulse.cancel();
            pulse = null;
        }
        recBtn.setScaleX(1f);
        recBtn.setScaleY(1f);
    }

    private void stopAndTranscribe() {
        recording = false;
        stopPulse();
        AudioRecord ar = audioRecord;
        audioRecord = null;
        try {
            if (ar != null) {
                ar.stop();
                ar.release();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (recThread != null) recThread.join();
        } catch (InterruptedException ignored) {
        }
        byte[] data = (pcm == null) ? new byte[0] : pcm.toByteArray();
        recBtn.setText("录音");
        GradientDrawable off = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{REC_A, REC_B});
        off.setShape(GradientDrawable.OVAL);
        recBtn.setBackground(off);
        if (data.length < SR / 2) {
            status.setText("录音太短，再试一次");
            content.setText("录音太短。");
            return;
        }
        final int secs = data.length / 2 / SR;
        status.setText("本机转写中…（" + secs + " 秒录音）");
        recBtn.setEnabled(false);
        working++;
        new Thread(() -> {
            try {
                String t = transcribe(data);
                String rule = t.isEmpty() ? "" : Summarizer.summarize(t);
                ui.post(() -> {
                    working--;
                    lastText = t;
                    lastRule = rule;
                    lastAi = "";
                    selectTab(false);
                    actions.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
                    status.setText("完成 · 本机转写 · " + secs + " 秒 · 未联网");
                    recBtn.setEnabled(true);
                    if (!t.isEmpty()) Store.save(this, t, rule);
                    if (!t.isEmpty() && LlmSummary.ready(this)) startAiSummary();
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    working--;
                    status.setText("转写失败：" + e.getMessage());
                    recBtn.setEnabled(true);
                });
            }
        }).start();
    }

    // ---------- 模型加载/释放 ----------

    private void loadModels() {
        if (modelsLoaded || working > 0) return;
        status.setText("正在加载模型…");
        modelChip.setText("加载中…");
        working++;
        new Thread(() -> {
            try {
                ensureAsr();
                ensureTts();
                ui.post(() -> {
                    working--;
                    modelsLoaded = true;
                    modelChip.setText("模型已加载");
                    modelChip.setTextColor(PRIMARY_DARK);
                    modelChip.setBackground(rounded(CHIP_BG, 20));
                    status.setText("模型已加载 · 可离线转写与朗读");
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    working--;
                    modelChip.setText("模型未加载");
                    status.setText("模型加载失败：" + e.getMessage());
                });
            }
        }).start();
    }

    private void releaseModels() {
        if (asr != null) {
            try {
                asr.release();
            } catch (Throwable ignored) {
            }
            asr = null;
        }
        if (ttsModel != null) {
            try {
                ttsModel.free();
            } catch (Throwable ignored) {
            }
            ttsModel = null;
        }
        LlmSummary.free();
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        modelsLoaded = false;
        modelChip.setText("模型未加载");
        modelChip.setTextColor(MUTED);
        modelChip.setBackground(rounded(TRACK, 20));
        status.setText("模型已释放 · 点「模型未加载」再加载");
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (recording) {
            try {
                stopAndTranscribe();
            } catch (Throwable ignored) {
            }
        }
        if (working == 0) releaseModels();
    }

    // ---------- AI 纪要 ----------

    private void askDownloadModel() {
        new AlertDialog.Builder(this)
                .setTitle("下载本地大模型")
                .setMessage("AI 纪要使用 Qwen3-4B 本地模型（约 2.5GB，只需下载一次，之后完全离线）。\n\n下载需要联网，模型只存在本机，不会上传录音。")
                .setPositiveButton("下载并生成", (d, w) -> downloadModelAndSummarize())
                .setNegativeButton("取消", null)
                .show();
    }

    private void downloadModelAndSummarize() {
        if (modelDownloading) return;
        modelDownloading = true;
        status.setText("准备下载模型…");
        new Thread(() -> {
            File target = LlmSummary.modelFile(this);
            File part = new File(target.getAbsolutePath() + ".part");
            try {
                URL url = new URL(MODEL_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "TingJi/1.0");
                conn.connect();
                long total = conn.getContentLengthLong();
                long done = 0;
                long lastPct = -1;
                try (InputStream in = conn.getInputStream();
                     OutputStream os = new BufferedOutputStream(new FileOutputStream(part), 1 << 20)) {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            long pct = done * 100 / total;
                            if (pct != lastPct) {
                                lastPct = pct;
                                final long p = pct;
                                ui.post(() -> status.setText("下载本地大模型… " + p + "%"));
                            }
                        }
                    }
                }
                if (!part.renameTo(target)) {
                    try (InputStream in = new FileInputStream(part);
                         OutputStream os = new FileOutputStream(target)) {
                        byte[] buf = new byte[1 << 20];
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    }
                    part.delete();
                }
                modelDownloading = false;
                ui.post(() -> {
                    status.setText("模型已就绪，开始生成 AI 纪要…");
                    startAiSummary();
                });
            } catch (Throwable e) {
                modelDownloading = false;
                ui.post(() -> status.setText("模型下载失败：" + e.getMessage()));
            }
        }).start();
    }

    private void startAiSummary() {
        if (aiBusy || lastText.isEmpty()) return;
        if (!LlmSummary.ready(this)) return;
        aiBusy = true;
        status.setText("AI 纪要生成中…（QWEN3-4B 本机推理，可能需要一两分钟）");
        final String text = lastText;
        working++;
        new Thread(() -> {
            try {
                String s = LlmSummary.summarize(this, text);
                ui.post(() -> {
                    working--;
                    aiBusy = false;
                    if (s == null || s.isEmpty()) {
                        lastAi = lastRule;
                        status.setText("AI 纪要失败，已用规则摘要");
                    } else {
                        lastAi = s;
                        status.setText("AI 纪要完成 · 本机大模型 · 未联网");
                    }
                    selectTab(true);
                    Store.save(this, lastText, lastAi);
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    working--;
                    aiBusy = false;
                    lastAi = lastRule;
                    status.setText("AI 纪要失败：" + e.getMessage());
                    selectTab(true);
                });
            }
        }).start();
    }

    // ---------- 转写 ----------

    private String transcribe(byte[] data) throws IOException {
        ensureAsr();
        int total = data.length / 2;
        int chunk = SR * 25;
        ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        StringBuilder sb = new StringBuilder();
        for (int off = 0; off < total; off += chunk) {
            int n = Math.min(chunk, total - off);
            float[] samples = new float[n];
            for (int i = 0; i < n; i++) samples[i] = bb.getShort() / 32768.0f;
            OfflineStream stream = asr.createStream();
            try {
                stream.acceptWaveform(samples, SR);
                asr.decode(stream);
                OfflineRecognizerResult r = asr.getResult(stream);
                String t = r.getText().trim();
                if (!t.isEmpty()) sb.append(t);
            } finally {
                stream.release();
            }
        }
        return sb.toString();
    }

    private synchronized void ensureAsr() throws IOException {
        if (asr != null) return;
        File dir = new File(getFilesDir(), "sensevoice");
        File model = new File(dir, "model.int8.onnx");
        File tokens = new File(dir, "tokens.txt");
        if (!model.exists() || model.length() < 1000000) {
            ui.post(() -> status.setText("首次运行：解包本地转写模型…"));
            extractAsset("sensevoice/model.int8.onnx", model);
        }
        if (!tokens.exists()) extractAsset("sensevoice/tokens.txt", tokens);
        OfflineSenseVoiceModelConfig sv = new OfflineSenseVoiceModelConfig();
        sv.setModel(model.getAbsolutePath());
        sv.setLanguage("zh");
        sv.setUseInverseTextNormalization(true);
        OfflineModelConfig mc = new OfflineModelConfig();
        mc.setSenseVoice(sv);
        mc.setTokens(tokens.getAbsolutePath());
        mc.setNumThreads(4);
        mc.setDebug(false);
        mc.setProvider("cpu");
        OfflineRecognizerConfig rc = new OfflineRecognizerConfig();
        rc.setFeatConfig(new FeatureConfig());
        rc.setModelConfig(mc);
        rc.setDecodingMethod("greedy_search");
        asr = new OfflineRecognizer((android.content.res.AssetManager) null, rc);
    }

    // ---------- 朗读 ----------

    private void speakAll() {
        String s = tabAiSelected && !lastAi.isEmpty() ? lastAi : lastText;
        if (s.isEmpty()) {
            toast("还没有内容");
            return;
        }
        if (ttsBusy) {
            toast("正在合成/播放");
            return;
        }
        ttsBusy = true;
        status.setText("本地语音合成中…");
        working++;
        new Thread(() -> {
            try {
                ensureTts();
                String text = s.length() > 1500 ? s.substring(0, 1500) : s;
                GeneratedAudio audio = ttsModel.generate(text, 0, 1.0f);
                File wav = new File(getCacheDir(), "tts.wav");
                if (!audio.save(wav.getAbsolutePath())) throw new IOException("保存语音失败");
                ui.post(() -> {
                    working--;
                    status.setText("朗读中 · 本机合成 · 未联网");
                    playWav(wav);
                    ttsBusy = false;
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    working--;
                    status.setText("朗读失败：" + e.getMessage());
                    ttsBusy = false;
                });
            }
        }).start();
    }

    private synchronized void ensureTts() throws IOException {
        if (ttsModel != null) return;
        File dir = new File(getFilesDir(), "tts");
        File model = new File(dir, "model.onnx");
        File tokens = new File(dir, "tokens.txt");
        File lexicon = new File(dir, "lexicon.txt");
        File dict = new File(dir, "dict");
        File dateFst = new File(dir, "date.fst");
        File numberFst = new File(dir, "number.fst");
        if (!model.exists() || model.length() < 1000000) {
            ui.post(() -> status.setText("首次朗读：解包本地语音模型…"));
            extractAsset("tts/model.onnx", model);
        }
        if (!tokens.exists()) extractAsset("tts/tokens.txt", tokens);
        if (!lexicon.exists() && assetExists("tts/lexicon.txt")) extractAsset("tts/lexicon.txt", lexicon);
        if (!dict.exists()) copyAssetsDir("tts/dict", dict);
        if (!dateFst.exists()) extractAsset("tts/date.fst", dateFst);
        if (!numberFst.exists()) extractAsset("tts/number.fst", numberFst);
        OfflineTtsVitsModelConfig v = new OfflineTtsVitsModelConfig();
        v.setModel(model.getAbsolutePath());
        v.setTokens(tokens.getAbsolutePath());
        if (lexicon.exists()) v.setLexicon(lexicon.getAbsolutePath());
        if (dict.isDirectory()) v.setDictDir(dict.getAbsolutePath());
        v.setLengthScale(1.0f);
        OfflineTtsModelConfig mc = new OfflineTtsModelConfig();
        mc.setVits(v);
        mc.setNumThreads(4);
        mc.setDebug(false);
        mc.setProvider("cpu");
        OfflineTtsConfig c = new OfflineTtsConfig();
        c.setModel(mc);
        if (dateFst.exists() && numberFst.exists()) {
            c.setRuleFsts(dateFst.getAbsolutePath() + "," + numberFst.getAbsolutePath());
        }
        c.setMaxNumSentences(2);
        ttsModel = new OfflineTts((android.content.res.AssetManager) null, c);
    }

    private void playWav(File wav) {
        try {
            if (player != null) {
                player.release();
                player = null;
            }
            player = new MediaPlayer();
            player.setDataSource(wav.getAbsolutePath());
            player.prepare();
            player.start();
            player.setOnCompletionListener(mp -> status.setText("完成 · 本机转写 · 未联网"));
        } catch (Throwable e) {
            toast("播放失败：" + e.getMessage());
        }
    }

    // ---------- 操作 ----------

    private String allText() {
        if (lastText.isEmpty()) return "";
        String head = lastAi.isEmpty() ? lastRule : lastAi;
        return (head == null || head.isEmpty() ? "" : "【AI 纪要】\n" + head + "\n\n【原文】\n") + lastText;
    }

    private void copyAll() {
        if (lastText.isEmpty()) {
            toast("还没有转写内容");
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("听记", allText()));
        toast("已复制");
    }

    private void saveToDownloads() {
        if (lastText.isEmpty()) {
            toast("还没有转写内容");
            return;
        }
        try {
            String name = "听记-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(new Date()) + ".txt";
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/听记");
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) {
                toast("保存失败");
                return;
            }
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) os.write(allText().getBytes(StandardCharsets.UTF_8));
            }
            toast("已保存到 下载/听记/" + name);
        } catch (Throwable e) {
            toast("保存失败：" + e.getMessage());
        }
    }

    private void shareAll() {
        if (lastText.isEmpty()) {
            toast("还没有内容");
            return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, allText());
        startActivity(Intent.createChooser(i, "分享"));
    }

    private void showHistory() {
        List<Store.Session> list = Store.list(this);
        if (list.isEmpty()) {
            toast("还没有历史记录");
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            Store.Session s = list.get(i);
            items[i] = s.title + "\n" + s.date;
        }
        new AlertDialog.Builder(this)
                .setTitle("历史记录")
                .setItems(items, (d, which) -> {
                    Store.Session s = list.get(which);
                    lastText = s.text;
                    lastAi = s.summary;
                    lastRule = s.summary;
                    selectTab(false);
                    actions.setVisibility(s.text.isEmpty() ? View.GONE : View.VISIBLE);
                    status.setText("已载入：" + s.title);
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    // ---------- tab ----------

    private void selectTab(boolean ai) {
        tabAiSelected = ai;
        styleTab(tabOriginal, !ai);
        styleTab(tabAi, ai);
        if (!ai) {
            content.setText(lastText.isEmpty() ? "点上面的「录音」开始，停止后自动本机转写。" : lastText);
            return;
        }
        if (!lastAi.isEmpty()) {
            content.setText(lastAi);
            return;
        }
        if (aiBusy) {
            content.setText("AI 纪要生成中…（Qwen3-4B 本机推理）");
        } else if (!LlmSummary.ready(this)) {
            content.setText("AI 纪要使用 Qwen3-4B 本地模型（约 2.5GB，一次下载，之后全离线）。\n点这里下载 →");
            content.setOnClickListener(v -> askDownloadModel());
        } else {
            content.setText("点一下「AI 纪要」生成，或录音结束后自动生成。");
        }
    }

    private void styleTab(TextView v, boolean selected) {
        if (selected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFFFFFFF);
            bg.setCornerRadius(dp(11));
            bg.setStroke(dp(1), BORDER);
            v.setBackground(bg);
            v.setTextColor(TEXT);
            v.setElevation(dp(1));
        } else {
            v.setBackground(null);
            v.setTextColor(MUTED);
            v.setElevation(0);
        }
    }

    // ---------- UI 工具 ----------

    private TextView chip(String label, int bg, int textColor) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextSize(12);
        v.setTextColor(textColor);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(14), dp(7), dp(14), dp(7));
        v.setBackground(rounded(bg, 20));
        return v;
    }

    private void addAction(LinearLayout row, String label, View.OnClickListener l) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextSize(14);
        v.setTextColor(PRIMARY_DARK);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CHIP_BG);
        g.setCornerRadius(dp(14));
        v.setBackground(g);
        v.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(v, lp);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private int dp(int v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private boolean assetExists(String name) {
        try (InputStream in = getAssets().open(name)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void extractAsset(String name, File out) throws IOException {
        File dir = out.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        File tmp = new File(out.getAbsolutePath() + ".tmp");
        try (InputStream in = getAssets().open(name);
             OutputStream os = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 20)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        }
        if (!tmp.renameTo(out)) {
            try (InputStream in = new FileInputStream(tmp);
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 20)) {
                byte[] buf = new byte[1 << 20];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            tmp.delete();
        }
    }

    private void copyAssetsDir(String assetDir, File outDir) throws IOException {
        if (!outDir.exists()) outDir.mkdirs();
        String[] children = getAssets().list(assetDir);
        if (children == null) return;
        for (String name : children) {
            String assetPath = assetDir + "/" + name;
            File out = new File(outDir, name);
            try (InputStream probe = getAssets().open(assetPath)) {
                extractAsset(assetPath, out);
            } catch (IOException e) {
                copyAssetsDir(assetPath, out);
            }
        }
    }

    @Override
    protected void onDestroy() {
        recording = false;
        stopPulse();
        try {
            if (audioRecord != null) {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
            }
        } catch (Throwable ignored) {
        }
        if (asr != null) {
            try {
                asr.release();
            } catch (Throwable ignored) {
            }
        }
        if (ttsModel != null) {
            try {
                ttsModel.free();
            } catch (Throwable ignored) {
            }
        }
        LlmSummary.free();
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
        }
        super.onDestroy();
    }
}
