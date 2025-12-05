package org.example.web_server.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.HashMap;

public class JWT {

    private static final String SECRET = "your-secret-key-123";
    private static final String HMAC_ALGO = "HmacSHA256";

    private static String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] base64UrlDecode(String str) {
        return Base64.getUrlDecoder().decode(str);
    }

    private static String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            return base64UrlEncode(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String toJson(Map<String, Object> map) {
        StringBuilder json = new StringBuilder("{");
        for (Map.Entry<String, Object> e : map.entrySet()) {
            json.append("\"").append(e.getKey()).append("\":");
            if (e.getValue() instanceof Number) json.append(e.getValue());
            else json.append("\"").append(e.getValue()).append("\"");
            json.append(",");
        }
        return json.substring(0, json.length() - 1) + "}";
    }

    public static String createToken(Map<String, Object> payload) {
        Map<String, Object> header = new HashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        String h = base64UrlEncode(toJson(header).getBytes());
        String p = base64UrlEncode(toJson(payload).getBytes());
        String s = sign(h + "." + p);

        return h + "." + p + "." + s;
    }

    public static boolean verifyToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return false;
            String h = parts[0];
            String p = parts[1];
            String s = parts[2];
            return sign(h + "." + p).equals(s);
        } catch (Exception e) {
            return false;
        }
    }

    public static String getPayload(String token) {
        try {
            return new String(base64UrlDecode(token.split("\\.")[1]));
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean verifyTokenWithExp(String token) {
        if (!verifyToken(token)) return false;
        String json = getPayload(token);
        if (json == null) return false;

        String key = "\"exp\":";
        int pos = json.indexOf(key);
        if (pos == -1) return false;

        int start = pos + key.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);

        long exp = Long.parseLong(json.substring(start, end).trim());
        return System.currentTimeMillis() < exp;
    }

    public static String getRole(String token) {
        if (!verifyToken(token)) return null;
        String json = getPayload(token);
        if (json == null) return null;

        String key = "\"role\":";
        int pos = json.indexOf(key);
        if (pos == -1) return null;

        int start = pos + key.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);

        return json.substring(start, end).trim();
    }

    public static boolean isAdmin(String token) {
        if (!verifyToken(token)) return false;
        String role = getRole(token);
        if (role == null) return false;
        return role.equals("admin");
    }
}

