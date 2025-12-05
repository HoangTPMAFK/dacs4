package org.example.web_server.util;

public final class AvatarUtils {

    private AvatarUtils() {
    }

    public static String buildAvatarUrl(String avatarPath) {
        if (avatarPath == null || avatarPath.isBlank()) {
            return null;
        }

        String normalized = avatarPath.replace("\\", "/").trim();
        int lastSlash = normalized.lastIndexOf('/');
        if (lastSlash >= 0) {
            normalized = normalized.substring(lastSlash + 1);
        }

        if (normalized.isBlank()) {
            return null;
        }

        return "/static/" + normalized;
    }
}

