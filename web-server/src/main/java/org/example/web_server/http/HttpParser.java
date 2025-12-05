package org.example.web_server.http;

import com.fasterxml.jackson.databind.JsonNode;
import org.example.web_server.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.netty.handler.codec.http.*;
import io.netty.contrib.handler.codec.http.multipart.*;

import java.io.File;

public class HttpParser {
    private final static Logger logger = LoggerFactory.getLogger(HttpParser.class);

    private static final int CR = 0x0D; // '\r'
    private static final int LF = 0x0A; // '\n'

    public HttpRequest parseHttpRequest(InputStream inputStream) throws HttpParsingException {
        BufferedInputStream bufferedInputStream = new BufferedInputStream(inputStream);
        HttpRequest request = new HttpRequest();

        try {
            parseRequestLine(bufferedInputStream, request);
            parseHeaders(bufferedInputStream, request);

            if (request.getMethod() != null) {
                String methodName = request.getMethod().name();
                if (methodName.equals("POST") || methodName.equals("DELETE")
                        || methodName.equals("PUT") || methodName.equals("PATCH")) {

                    String contentType = request.getHeader("Content-Type");
                    if (contentType == null) {
                        return request;
                    }

                    String normalizedContentType = contentType.toLowerCase();
                    int contentLength = getContentLength(request);
                    if (contentLength == 0) {
                        return request;
                    }

                    byte[] bodyBytes = readBodyBytes(bufferedInputStream, contentLength);

                    if (normalizedContentType.contains("multipart/form-data")) {
                        try {
                            parseMultipartBody(request, bodyBytes);
                        } catch (Exception e) {
                            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                        }
                    } else if (normalizedContentType.startsWith("application/x-www-form-urlencoded")
                            || normalizedContentType.startsWith("application/json")) {
                        parseBody(bodyBytes, request, normalizedContentType);
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return request;
    }

    private void parseRequestLine(InputStream inputStream, HttpRequest request) throws IOException, HttpParsingException {
        String requestLine = readLine(inputStream);
        if (requestLine == null || requestLine.isBlank()) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }

        logger.debug("Request line to process: {}", requestLine);
        String[] parts = requestLine.split("\\s+");
        if (parts.length != 3) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }

        request.setMethod(parts[0]);
        request.setRequestTarget(parts[1]);

        if (request.getRequestTarget().contains("?")) {
            String[] targetParts = request.getRequestTarget().split("\\?", 2);
            if (targetParts.length == 2) {
                parseUrlParameters(targetParts[1], request);
                request.setRequestTarget(targetParts[0]);
            }
        }

        try {
            request.setHttpVersion(parts[2]);
        } catch (BadHttpVersionException e) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }

    public void parseUrlParameters(String parameters, HttpRequest request) throws HttpParsingException {
        String[] pairs = parameters.split("&");
        for (String pair : pairs) {
            String[] keyValue = pair.split("=", 2);
            if (keyValue.length == 2) {
                try {
                    String key = decodeUrl(keyValue[0]);
                    String value = decodeUrl(keyValue[1]);
                    request.addParameter(key, value);
                } catch (HttpParsingException e) {
                    throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                }
            }
        }
    }

    private void parseHeaders(InputStream inputStream, HttpRequest request) throws IOException, HttpParsingException {
        String line;
        while ((line = readLine(inputStream)) != null) {
            if (line.isEmpty()) {
                return;
            }
            StringBuilder builder = new StringBuilder(line);
            procesSingleHeaderField(builder, request);
        }
    }

    public void procesSingleHeaderField(StringBuilder processingDataBuffer, HttpRequest request) throws HttpParsingException {
        String rawReaderField = processingDataBuffer.toString();
        Pattern pattern = Pattern.compile("^(?<fieldName>[!#$%&’*+\\-./^_‘|˜\\dA-Za-z]+):\\s?(?<fieldValue>[!#$%&’*+\\-./^_‘|˜(),:;<=>?@[\\\\]{}\" \\dA-Za-z]+)\\s?$");

//        System.out.println(rawReaderField);
        Matcher matcher = pattern.matcher(rawReaderField);
        if (matcher.matches()) {
            String fieldName = matcher.group("fieldName");
            String fieldValue = matcher.group("fieldValue");
            request.addHeader(fieldName, fieldValue);
        } else {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }

    private void parseBody(byte[] bodyBytes, HttpRequest request, String normalizedContentType) throws HttpParsingException {
        if (bodyBytes.length == 0) {
            return;
        }

        String body = new String(bodyBytes, StandardCharsets.UTF_8);

        if (normalizedContentType.startsWith("application/x-www-form-urlencoded")) {
            parseUrlEncodedBody(body, request);
        } else if (normalizedContentType.startsWith("application/json")) {
            parseJsonBody(body, request);
        }
    }

    private void parseUrlEncodedBody(String body, HttpRequest request) throws HttpParsingException {
        String[] pairs = body.split("&");
        for (String pair : pairs) {
            String[] keyValue = pair.split("=", 2);
            if (keyValue.length == 2) {
                try {
                    String key = decodeUrl(keyValue[0]);
                    String value = decodeUrl(keyValue[1]);
                    request.addBodyContent(key, value);
                } catch (HttpParsingException e) {
                    throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                }
            }
        }
    }

    private String decodeUrl(String value) throws HttpParsingException {
        try {
            return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }

    private void parseJsonBody(String body, HttpRequest request) throws HttpParsingException {
        try {
            JsonNode rootNode = Json.parse(body);
            extractJsonNode("", rootNode, request);
        } catch (Exception e) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }

    private void extractJsonNode(String parentKey, JsonNode node, HttpRequest request) {
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String key = parentKey.isEmpty()
                        ? entry.getKey()
                        : parentKey + "." + entry.getKey();

                extractJsonNode(key, entry.getValue(), request);
            });

        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                String key = parentKey + "[" + i + "]";
                extractJsonNode(key, node.get(i), request);
            }

        } else {
            request.addBodyContent(parentKey, node.asText());
        }
    }

    public void parseMultipartBody(HttpRequest request, byte[] bodyBytes) throws Exception {
        String contentType = request.getHeader("Content-Type");
        String boundary = extractBoundary(contentType);
        String boundaryLine = "--" + boundary;

        String raw = new String(bodyBytes, StandardCharsets.ISO_8859_1);
        String[] parts = raw.split(Pattern.quote(boundaryLine));

        MultipartBody multipartBody = request.getMultipartBody();

        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }

            if (part.startsWith("--")) {
                continue;
            }

            if (part.startsWith("\r\n")) {
                part = part.substring(2);
            }

            int headerEndIndex = part.indexOf("\r\n\r\n");
            if (headerEndIndex < 0) {
                continue;
            }

            String header = part.substring(0, headerEndIndex);
            String content = part.substring(headerEndIndex + 4);

            String cd = Arrays.stream(header.split("\r\n"))
                    .filter(h -> h.toLowerCase().startsWith("content-disposition"))
                    .findFirst()
                    .orElse(null);
            if (cd == null) {
                continue;
            }

            String contentTypePart = Arrays.stream(header.split("\r\n"))
                    .filter(h -> h.toLowerCase().startsWith("content-type"))
                    .map(h -> h.split(":", 2)[1].trim())
                    .findFirst()
                    .orElse("application/octet-stream");

            Matcher nameM = Pattern.compile("name=\"(.*?)\"").matcher(cd);
            if (!nameM.find()) {
                continue;
            }
            String name = nameM.group(1);

            Matcher fileM = Pattern.compile("filename=\"(.*?)\"").matcher(cd);
            String filename = fileM.find() ? fileM.group(1) : null;

            byte[] contentBytes = content.getBytes(StandardCharsets.ISO_8859_1);

            if (filename == null || filename.isEmpty()) {
                String strData = new String(contentBytes, StandardCharsets.UTF_8);
                multipartBody.addBody(name, strData);
            } else {
                multipartBody.addFile(filename, new FileUpload(contentTypePart, contentBytes));
                saveUploadedFile(filename, contentBytes);
            }
        }

        request.setMultipartBody(multipartBody);
    }

    private int getContentLength(HttpRequest request) throws HttpParsingException {
        String contentLengthValue = request.getHeader("Content-Length");
        if (contentLengthValue == null) {
            return 0;
        }

        try {
            int contentLength = Integer.parseInt(contentLengthValue);
            if (contentLength < 0) {
                throw new NumberFormatException("Negative content length");
            }
            return contentLength;
        } catch (NumberFormatException e) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }

    private byte[] readBodyBytes(InputStream inputStream, int contentLength) throws IOException, HttpParsingException {
        byte[] buffer = new byte[contentLength];
        int totalRead = 0;

        while (totalRead < contentLength) {
            int read = inputStream.read(buffer, totalRead, contentLength - totalRead);
            if (read == -1) {
                throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            }
            totalRead += read;
        }
        return buffer;
    }

    private String readLine(InputStream inputStream) throws IOException, HttpParsingException {
        StringBuilder line = new StringBuilder();
        int current;
        while ((current = inputStream.read()) >= 0) {
            if (current == CR) {
                int next = inputStream.read();
                if (next == LF) {
                    break;
                }
                throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            }
            line.append((char) current);
        }

        if (current < 0 && line.length() == 0) {
            return null;
        }

        return line.toString();
    }

    private String extractBoundary(String contentType) throws HttpParsingException {
        if (contentType == null) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }

        String[] parts = contentType.split(";");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.toLowerCase().startsWith("boundary=")) {
                String boundary = trimmed.substring(trimmed.indexOf('=') + 1).trim();
                if (boundary.startsWith("\"") && boundary.endsWith("\"") && boundary.length() >= 2) {
                    boundary = boundary.substring(1, boundary.length() - 1);
                }
                return boundary;
            }
        }

        throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
    }

    private void saveUploadedFile(String fileName, byte[] data) {
        try {
            File dir = new File("uploads");
            if (!dir.exists()) dir.mkdirs();

            FileOutputStream fos = new FileOutputStream("uploads/" + fileName);
            fos.write(data);
            fos.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
