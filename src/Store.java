package com.aigo.app;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 本地历史记录：存在应用私有目录，不上传 */
public class Store {
    public static class Session {
        public final File file;
        public final String title;
        public final String date;
        public final String text;
        public final String summary;

        Session(File f, String title, String date, String text, String summary) {
            this.file = f;
            this.title = title;
            this.date = date;
            this.text = text;
            this.summary = summary;
        }
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "sessions");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static void save(Context c, String text, String summary) {
        if (text == null || text.trim().isEmpty()) return;
        try {
            String ts = String.valueOf(System.currentTimeMillis());
            File f = new File(dir(c), ts + ".txt");
            String title = text.trim().replace('\n', ' ');
            if (title.length() > 24) title = title.substring(0, 24);
            String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date());
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
                w.write(title + "\n" + date + "\n==TEXT==\n" + text + "\n==SUM==\n" + (summary == null ? "" : summary));
            }
        } catch (Exception ignored) {
        }
    }

    public static List<Session> list(Context c) {
        List<Session> out = new ArrayList<>();
        File[] fs = dir(c).listFiles();
        if (fs == null) return out;
        Arrays.sort(fs, Comparator.comparingLong(File::lastModified).reversed());
        for (File f : fs) {
            if (!f.getName().endsWith(".txt")) continue;
            try {
                String[] parts = readParts(f);
                out.add(new Session(f, parts[0], parts[1], parts[2], parts[3]));
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private static String[] readParts(File f) throws Exception {
        String title = "", date = "", text = "", sum = "";
        StringBuilder cur = new StringBuilder();
        int part = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (part == 0) {
                    title = line;
                    part = 1;
                } else if (part == 1) {
                    date = line;
                    part = 2;
                } else if (part == 2) {
                    if (line.equals("==TEXT==")) part = 3;
                } else if (part == 3) {
                    if (line.equals("==SUM==")) {
                        text = cur.toString();
                        cur.setLength(0);
                        part = 4;
                    } else {
                        cur.append(line).append("\n");
                    }
                } else {
                    sum = sum + line + "\n";
                }
            }
        }
        return new String[]{title, date, text.trim(), sum.trim()};
    }
}
