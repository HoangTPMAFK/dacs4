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

    private static final int SP = 0x20;
    private static final int CR = 0x0D; // '\r'
    private static final int LF = 0x0A; // '\n'

    public HttpRequest parseHttpRequest(InputStream inputStream) throws HttpParsingException {
        InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);

        HttpRequest request = new HttpRequest();
        try {
            parseRequestLine(reader, request);
        } catch (IOException e) {
            e.printStackTrace();
        }
        try {
            parseHeaders(reader, request);
        } catch (IOException e) {
            e.printStackTrace();
        }
        try {
            if (request.getMethod() != null) {
                if (
                    request.getMethod().name().equals("POST") ||
                    request.getMethod().name().equals("DELETE") ||
                    request.getMethod().name().equals("PUT") ||
                    request.getMethod().name().equals("PATCH")
                ) {
                    if (request.getHeader("Content-Type").contains("multipart/form-data")) {
                        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                        int contentLength = Integer.parseInt(request.getHeader("Content-Length"));
                        int b;
                        int len = 0;

                        while ((b = inputStream.read()) >= 0) {
                            buffer.write(b);   // append byte
                            len++;
                            if (len == contentLength) break;
                        }

                        byte[] bodyBytes = buffer.toByteArray();
                        System.out.println("Ended");

                        try {
                            parseMultipartBody(request, bodyBytes);
                        } catch (Exception e) {
                            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                        }
                    } else if (request.getHeader("Content-Type").equals("application/x-www-form-urlencoded")
                            || request.getHeader("Content-Type").equals("application/json")) {
                        parseBody(reader, request);
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return request;
    }

    public void parseRequestLine(InputStreamReader reader, HttpRequest request) throws IOException, HttpParsingException {
        StringBuilder processDataBuffer = new StringBuilder();
        boolean methodParsed = false;
        boolean requestTargetParsed = false;
        int _byte;
        while ((_byte = reader.read()) >= 0) {
            if (_byte == CR) {
                _byte = reader.read();
                if (_byte == LF) {
                    logger.debug("Request line to process: {}", processDataBuffer.toString());
                    if (!requestTargetParsed) {
                        throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                    }
                    try {
                        request.setHttpVersion(processDataBuffer.toString());
                    } catch (BadHttpVersionException e) {
                        throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                    }
                    return;
                } else {
                    throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                }
            }
            if (_byte == SP) {
                if (!methodParsed) {
                    logger.debug("Request line to process: {}", processDataBuffer.toString());
                    request.setMethod(processDataBuffer.toString());
                    methodParsed = true;
                } else if (!requestTargetParsed) {
                    logger.debug("Request line to process: {}", processDataBuffer.toString());
                    request.setRequestTarget(processDataBuffer.toString());
                    if (request.getRequestTarget().contains("?")) {
                        String[] parts = request.getRequestTarget().split("\\?", 2);
                        if (parts.length == 2) {
                            parseUrlParameters(parts[1], request);
                            request.setRequestTarget(parts[0]);
                        }
                    }
                    requestTargetParsed = true;
                } else {
                    throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                }
                processDataBuffer.delete(0, processDataBuffer.length());
            } else {
                processDataBuffer.append((char)_byte);
                if (!methodParsed) {
                    if (processDataBuffer.length() > HttpMethod.MAX_LENGTH) {
                        throw new HttpParsingException(HttpStatusCode.SERVER_ERROR_501_NOT_IMPLEMENTED);
                    }
                }
            }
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

    public void parseHeaders(InputStreamReader reader, HttpRequest request) throws IOException, HttpParsingException {
        StringBuilder processingDataBuilder = new StringBuilder();
        boolean crlfFound = false;
        int _byte;
        while ((_byte = reader.read()) >= 0) {
            if (_byte == CR) {
                _byte = reader.read();
                if (_byte == LF) {
                    if (!crlfFound) {
                        crlfFound = true;
                        procesSingleHeaderField(processingDataBuilder, request);
                        processingDataBuilder.delete(0, processingDataBuilder.length());
                    } else {
                        return;
                    }
                } else {
                    throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
                }
            } else {
                crlfFound = false;
                processingDataBuilder.append((char)_byte);
            }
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

    public void parseBody(InputStreamReader reader, HttpRequest request) throws IOException, HttpParsingException {
        String contentLengthValue = request.getHeader("Content-Length");
        if (contentLengthValue == null) {
            return;
        }

        int contentLength;
        try {
            contentLength = Integer.parseInt(contentLengthValue);
        } catch (NumberFormatException e) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }

        if (contentLength < 0) {
            throw new HttpParsingException(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }

        char[] bodyChars = new char[contentLength];
        int readTotal = 0;

        try {
            while (readTotal < contentLength) {
                int readNow = reader.read(bodyChars, readTotal, contentLength - readTotal);
                if (readNow == -1) break;
                readTotal += readNow;
            }
        } catch (IOException e) {
            throw new HttpParsingException(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }

        String body = new String(bodyChars);

        String contentType = request.getHeader("Content-Type");
        if (contentType != null) {
            if (contentType.equals("application/x-www-form-urlencoded")) {
                parseUrlEncodedBody(body, request);
            } else if (contentType.equals("application/json")) {
                parseJsonBody(body, request);
            }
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
        String boundary = contentType.split("boundary=")[1];
        String boundaryLine = "--" + boundary;
        String endBoundary = boundaryLine + "--";

        String raw = new String(bodyBytes, StandardCharsets.ISO_8859_1);
        String[] parts = raw.split(boundaryLine);

        for (String part: parts) {
            if (part.startsWith("--")) continue;
            int headerEndIndex = part.indexOf("\r\n\r\n");
            if (headerEndIndex < 0) continue;
            String header = part.substring(0, headerEndIndex);
            String content = part.substring(headerEndIndex + 4);
            MultipartBody multipartBody = request.getMultipartBody();
            String cd = Arrays.stream(header.split("\r\n"))
                    .filter(h -> h.startsWith("Content-Disposition"))
                    .findFirst().orElse(null);
            String contentTypePart = Arrays.stream(header.split("\r\n"))
                    .filter(h -> h.startsWith("Content-Type"))
                    .map(h -> h.split(":", 2)[1].trim())
                    .findFirst()
                    .orElse("application/octet-stream");
            Matcher nameM = Pattern.compile("name=\"(.*?)\"").matcher(cd);
            String name = null;
            if (nameM.find()) {
                name = nameM.group(1);
            } else {
                continue;
            }
            String filename = null;
            Matcher fileM = Pattern.compile("filename=\"(.*?)\"").matcher(cd);
            if (fileM.find()) {
                filename = fileM.group(1);
            }
            if (filename == null || filename.isEmpty()) {
                String strData = new String(content.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
                multipartBody.addBody(name, strData);
            } else {
                multipartBody.addFile(filename, new FileUpload(contentTypePart, content.getBytes(StandardCharsets.ISO_8859_1)));
                saveUploadedFile(filename, content.getBytes(StandardCharsets.ISO_8859_1));
            }
            request.setMultipartBody(multipartBody);
        }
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
