package org.example.web_server.controller;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.view.View;

public class HelloController {

    public void hello(HttpRequest request, HttpResponse response) {
        View view = View.load("hello.html");
        view.putValue("page_title", "Hello World");
        view.putValue("title", "Hello World!");
        view.putValue("message", "Welcome to our Blog Website. This page is rendered using the View system with <% %> template syntax.");
        view.putValue("content", "<a href='/blogs' class='btn'>View Blogs</a><a href='/login.html' class='btn' style='background-color: #28a745;'>Login</a>");
        view.render(response);
    }

    public void user(HttpRequest request, HttpResponse response) {
        try {
            String idStr = request.getPathParam("id");
            if (idStr == null) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Invalid Request");
                errorView.putValue("message", "User ID is required");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
                return;
            }

            int id = Integer.parseInt(idStr);

            View view = View.load("hello.html");
            view.putValue("page_title", "User Profile");
            view.putValue("title", "User Profile");
            view.putValue("message", "User ID: " + id + " - This demonstrates dynamic content rendering with the View system.");
            view.putValue("content", "<a href='/hello' class='btn'>Back to Hello</a><a href='/blogs' class='btn'>View Blogs</a>");
            view.render(response);
        } catch (NumberFormatException e) {
            View errorView = View.load("error.html");
            errorView.putValue("title", "Invalid User ID");
            errorView.putValue("message", "The user ID must be a valid number");
            errorView.putValue("details_style", "display: none;");
            errorView.render(response);
        } catch (Exception e) {
            View errorView = View.load("error.html");
            errorView.putValue("title", "Error");
            errorView.putValue("message", "An unexpected error occurred");
            errorView.putValue("details", e.getMessage());
            errorView.putValue("details_style", e.getMessage() != null ? "" : "display: none;");
            errorView.render(response);
        }
    }
}
