package org.example.web_server.core;

import org.example.web_server.controller.HelloController;
import org.example.web_server.controller.UserController;
import org.example.web_server.http.HttpParser;
import org.example.web_server.http.HttpParsingException;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.routing.Router;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.Socket;

public class HttpConnectionWokerThread extends Thread{

    private Socket socket;
    private Router router;
    private final static Logger logger = LoggerFactory.getLogger(HttpConnectionWokerThread.class);

    public HttpConnectionWokerThread(Socket socket, Router router) {
        this.socket = socket;
        this.router = router;
    }

    @Override
    public void run() {
        InputStream inputStream = null;
//        OutputStream outputStream = null;
        HttpParser parser = new HttpParser();
        HttpRequest request = null;
        HttpResponse response = null;
        try {
            inputStream = this.socket.getInputStream();
            try {
                request = parser.parseHttpRequest(inputStream);

            } catch (HttpParsingException e) {
                throw new RuntimeException(e);
            }
//            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            response = new HttpResponse(this.socket.getOutputStream());
            router.handle(request, response);

//            final String CRLF = "\r\n";

//            String html = "<html><head><title>Simple Java Http Server</title></head>"
//                    + "<body>\n"
//                    + "<h1>Hello World!</h1>\n"
//                    + "<p>Your request url is: " + request.getRequestTarget() + "</p>\n"
//                    + "<p>Your user agent: " + request.getHeader("User-Agent") + "</p>\n"
//                    + "<p>Your content length: " + request.getHeader("Content-Length") + "</p>\n"
//                    + "<p>Your content type: " + request.getHeader("Content-Type") + "</p>\n"
//                    + "<p>Your username: " + request.getBodyValue("username") + "</p>\n"
//                    + "<p>Your id is: " + request.getParameterValue("id") + "</p>\n"
//
//                    + "<h2>Upload File</h2>\n"
//                    + "<form method=\"POST\" enctype=\"multipart/form-data\" action=\"/\">\n"
//                    + "    <label>Username:</label><br>\n"
//                    + "    <input type=\"text\" name=\"username\"/><br><br>\n"
//                    + "    <label>Select file:</label><br>\n"
//                    + "    <input type=\"file\" name=\"myfile\"/><br><br>\n"
//                    + "    <button type=\"submit\">Upload</button>\n"
//                    + "</form>\n"
//
//                    + "</body></html>";

//            String responseStr = "HTTP/1.1 200 OK" + CRLF
//                    + "Content-Type: text/html; charset=UTF-8" + CRLF
//                    + "Content-Length: " + html.getBytes().length + CRLF
//                    + CRLF
//                    + html;
//            response.sendText(responseStr);
            logger.info("Connection processing finished!");
        } catch (IOException e) {
            logger.error("Problem with communication", e);
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException e) {

                }
            }
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException e) {

                }
            }
        }
    }
}
