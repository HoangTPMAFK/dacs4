package org.example.web_server.http;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class HttpResponse {

    private OutputStream output;
    private Map<String, String> headers = new HashMap<>();

    public HttpResponse(OutputStream output) {
        this.output = output;
    }

    public void addHeader(String key, String value) {
        headers.put(key, value);
    }

    private String buildCustomHeaders() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            sb.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
        }
        return sb.toString();
    }

    public void sendText(String text) {
        try {
            byte[] body = text.getBytes(StandardCharsets.UTF_8);
            String header =
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: text/plain; charset=UTF-8\r\n" +
                            "Content-Length: " + body.length + "\r\n" +
                            buildCustomHeaders() +
                            "Connection: close\r\n\r\n";

            output.write(header.getBytes());
            output.write(body);
            output.flush();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendHtml(String html) {
        try {
            byte[] body = html.getBytes(StandardCharsets.UTF_8);
            String header =
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: text/html; charset=UTF-8\r\n" +
                            "Content-Length: " + body.length + "\r\n" +
                            buildCustomHeaders() +
                            "Connection: close\r\n\r\n";

            output.write(header.getBytes());
            output.write(body);
            output.flush();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendJson(String json) {
        try {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            String header =
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: application/json; charset=UTF-8\r\n" +
                            "Content-Length: " + body.length + "\r\n" +
                            buildCustomHeaders() +
                            "Connection: close\r\n\r\n";

            output.write(header.getBytes());
            output.write(body);
            output.flush();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendBytes(byte[] data, String contentType) {
        try {
            String header =
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: " + contentType + "\r\n" +
                            "Content-Length: " + data.length + "\r\n" +
                            buildCustomHeaders() +
                            "Connection: close\r\n\r\n";

            output.write(header.getBytes());
            output.write(data);
            output.flush();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendError(HttpStatusCode status) {
        try {
            String bodyText = status.STATUS_CODE + " " + status.MESSAGE;

            String header =
                    "HTTP/1.1 " + status.STATUS_CODE + " " + status.MESSAGE + "\r\n" +
                            "Content-Type: text/plain; charset=UTF-8\r\n" +
                            "Content-Length: " + bodyText.length() + "\r\n" +
                            buildCustomHeaders() +
                            "Connection: close\r\n\r\n" +
                            bodyText;

            output.write(header.getBytes(StandardCharsets.UTF_8));
            output.flush();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
