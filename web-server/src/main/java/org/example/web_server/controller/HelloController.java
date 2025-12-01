package org.example.web_server.controller;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;

public class HelloController {

    public void hello(HttpRequest request, HttpResponse response) {
        response.sendText("Hello World!\n");
    }

    public void user(HttpRequest request, HttpResponse response) {
        try {
            int id = Integer.parseInt(request.getPathParam("id"));
            response.sendText(String.valueOf(id));
        } catch (Exception e) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
        }
    }
}
