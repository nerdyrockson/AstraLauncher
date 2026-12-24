package com.gathin.tvhome;

final class ReleaseVersion {
    private static final String FORMAT = "[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}";

    static boolean newer(String candidate, String installed) {
        if (!candidate.matches(FORMAT) || !installed.matches(FORMAT))
            throw new IllegalArgumentException("Expected a stable version");
        String[] next = candidate.split("\\."), current = installed.split("\\.");
        for (int i = 0; i < 3; i++) {
            int diff = Integer.parseInt(next[i]) - Integer.parseInt(current[i]);
            if (diff != 0) return diff > 0;
        }
        return false;
    }
}
