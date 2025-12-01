package org.example.web_server.http;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class HttpHeadersParserTest {

    private HttpParser httpParser;
    private Method parseHeaderMethod;

    @BeforeAll
    public void befoeClass() throws NoSuchMethodException {
        httpParser = new HttpParser();
        Class<HttpParser> cls = HttpParser.class;
        parseHeaderMethod = cls.getDeclaredMethod("parseHeaders", InputStreamReader.class, HttpRequest.class);
        parseHeaderMethod.setAccessible(true);
    }

    @Test
    public void testSingleHeader() throws InvocationTargetException, IllegalAccessException {
        HttpRequest request = new HttpRequest();
        parseHeaderMethod.invoke(
                httpParser,
                generateSingleHeaderTestCase(),
                request
        );
        assertEquals(1, request.getHeaderNames().size());
        assertEquals("localhost:8080", request.getHeader("Host"));
    }

    @Test
    public void testMutipleHeaders() throws InvocationTargetException, IllegalAccessException {
        HttpRequest request = new HttpRequest();
        parseHeaderMethod.invoke(
                httpParser,
                generateMutipleHeadersTestCase(),
                request
        );
        assertEquals(13, request.getHeaderNames().size());
    }

    @Test
    public void testHeaderWithSpaceBeforeColon() throws InvocationTargetException, IllegalAccessException {
        HttpRequest request = new HttpRequest();
        try {
            parseHeaderMethod.invoke(
                    httpParser,
                    generateHeaderWithSpaceBeforeColon(),
                    request
            );
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof HttpParsingException) {
                assertEquals(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST, ((HttpParsingException) e.getCause()).getErrorCode());
            }
        }
    }

    private InputStreamReader generateSingleHeaderTestCase() {
        String rawData = "Host: localhost:8080\r\n" +
                "\r\n";
        InputStream inputStream = new ByteArrayInputStream(
                rawData.getBytes(StandardCharsets.UTF_8)
        );
        InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
        return reader;
    }

    private InputStreamReader generateMutipleHeadersTestCase() {
        String rawData = "Host: localhost:8080\r\n" +
                "Connection: keep-alive\r\n" +
                "sec-ch-ua-platform: \"Linux\"\r\n" +
                "User-Agent: Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36\r\n" +
                "sec-ch-ua: \"Google Chrome\";v=\"141\", \"Not?A_Brand\";v=\"8\", \"Chromium\";v=\"141\"\r\n" +
                "sec-ch-ua-mobile: ?0\r\n" +
                "Accept: image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8\r\n" +
                "Sec-Fetch-Site: same-origin\r\n" +
                "Sec-Fetch-Mode: no-cors\r\n" +
                "Sec-Fetch-Dest: image\r\n" +
                "Referer: http://localhost:8080/\r\n" +
                "Accept-Encoding: gzip, deflate, br, zstd\r\n" +
                "Accept-Language: vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7,fr-FR;q=0.6,fr;q=0.5\r\n" +
                "\r\n";
        InputStream inputStream = new ByteArrayInputStream(
                rawData.getBytes(StandardCharsets.UTF_8)
        );
        InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
        return reader;
    }

    private InputStreamReader generateHeaderWithSpaceBeforeColon() {
        String rawData = "Host : localhost:8080\r\n" +
                "\r\n";
        InputStream inputStream = new ByteArrayInputStream(
                rawData.getBytes(StandardCharsets.UTF_8)
        );
        InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
        return reader;
    }
}
