package org.example.web_server.http;

public enum HttpMethod {
    GET, HEAD, POST, DELETE, PUT, PATCH;

    public static final int MAX_LENGTH;

    static {
        int tempMaxLength = 0;
        for (HttpMethod method: values()) {
            if (method.name().length() > tempMaxLength) {
                tempMaxLength = method.name().length();

            }
        }
        MAX_LENGTH = tempMaxLength;
    }
}
