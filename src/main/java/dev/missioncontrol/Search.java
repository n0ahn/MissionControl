package dev.missioncontrol;

import java.util.Locale;

/** Every query word must match, allowing small typos. */
public final class Search {
    public static boolean matches(String query, String text) {
        String hay = text.toLowerCase(Locale.ROOT);
        String[] words = hay.split("\\W+");
        outer:
        for (String q : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (hay.contains(q)) continue;
            int allowed = q.length() >= 7 ? 2 : q.length() >= 4 ? 1 : 0;
            for (String w : words) {
                if (allowed > 0 && distance(q, w) <= allowed) continue outer;
            }
            return false;
        }
        return true;
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j < row.length; j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int above = row[j];
                row[j] = Math.min(Math.min(above, row[j - 1]) + 1,
                        diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonal = above;
            }
        }
        return row[b.length()];
    }
}
