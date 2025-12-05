package org.example.web_server.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.Admin;
import org.example.web_server.model.ReportedBlog;
import org.example.web_server.model.ReportedComment;
import org.example.web_server.util.Json;
import org.example.web_server.util.JWT;
import org.example.web_server.view.View;

import io.ebean.DB;

public class AdminController {
    public void login(HttpRequest request, HttpResponse response) {
        String username = request.getBodyValue("username");
        String password = request.getBodyValue("password");

        Admin admin = DB.find(Admin.class)
                .where()
                .eq("username", username)
                .and()
                .eq("password", password)
                .findOne();

        if (admin == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("id", admin.getId());
        payload.put("username", admin.getUsername());
        payload.put("exp", System.currentTimeMillis() + 3600_000);
        payload.put("role", "admin");

        String token = JWT.createToken(payload);

        response.addHeader("Set-Cookie",
                "token=" + token + "; HttpOnly; Path=/; Max-Age=3600");

        response.sendJson(String.format(
            "{\n" +
            "  \"message\": \"Login success\",\n" +
            "  \"token\": \"%s\",\n" +
            "  \"id\": %d,\n" +
            "  \"username\": \"%s\"\n" +
            "}", token, admin.getId(), admin.getUsername()));
    }

    public void getAdminInfo(HttpRequest request, HttpResponse response) {
        if (!authenticateAdmin(request)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        Admin admin = DB.find(Admin.class, id);
        if (admin == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        response.sendJson(String.format(
            "{\n" +
            "  \"id\": %d,\n" +
            "  \"username\": \"%s\",\n" +
            "  \"fname\": \"%s\",\n" +
            "  \"lname\": \"%s\",\n" +
            "  \"email\": \"%s\"\n" +
            "}", admin.getId(), admin.getUsername(), admin.getFname(), admin.getLname(), admin.getEmail()));
    }

    public void getReportedBlogs(HttpRequest request, HttpResponse response) {
        if (!authenticateAdmin(request)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        try {
            List<ReportedBlog> reportedBlogs = DB.find(ReportedBlog.class)
                .fetch("blog")
                .fetch("blog.owner")
                .findList();

            // Create a simple JSON response to avoid serialization issues
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < reportedBlogs.size(); i++) {
                ReportedBlog report = reportedBlogs.get(i);
                if (i > 0) json.append(",");
                json.append(String.format(
                    "{\"id\":%d,\"blog\":{\"id\":%d,\"title\":\"%s\",\"content\":\"%s\",\"owner\":{\"id\":%d,\"username\":\"%s\",\"fname\":\"%s\",\"lname\":\"%s\"}}}",
                    report.getId(),
                    report.getBlog().getId(),
                    escapeJson(report.getBlog().getTitle()),
                    escapeJson(report.getBlog().getContent().substring(0, Math.min(200, report.getBlog().getContent().length()))),
                    report.getBlog().getOwner().getId(),
                    escapeJson(report.getBlog().getOwner().getUsername()),
                    escapeJson(report.getBlog().getOwner().getFname()),
                    escapeJson(report.getBlog().getOwner().getLname())
                ));
            }
            json.append("]");
            response.sendJson(json.toString());
        } catch (Exception e) {
            response.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }
    }

    public void getReportedComments(HttpRequest request, HttpResponse response) {
        if (!authenticateAdmin(request)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        try {
            List<ReportedComment> reportedComments = DB.find(ReportedComment.class)
                .fetch("comment")
                .fetch("comment.owner")
                .fetch("comment.blog")
                .findList();

            // Create a simple JSON response to avoid serialization issues
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < reportedComments.size(); i++) {
                ReportedComment report = reportedComments.get(i);
                if (i > 0) json.append(",");
                json.append(String.format(
                    "{\"id\":%d,\"comment\":{\"id\":%d,\"content\":\"%s\",\"owner\":{\"id\":%d,\"username\":\"%s\",\"fname\":\"%s\",\"lname\":\"%s\"},\"blog\":{\"id\":%d}}}",
                    report.getId(),
                    report.getComment().getId(),
                    escapeJson(report.getComment().getContent().substring(0, Math.min(200, report.getComment().getContent().length()))),
                    report.getComment().getOwner().getId(),
                    escapeJson(report.getComment().getOwner().getUsername()),
                    escapeJson(report.getComment().getOwner().getFname()),
                    escapeJson(report.getComment().getOwner().getLname()),
                    report.getComment().getBlog().getId()
                ));
            }
            json.append("]");
            response.sendJson(json.toString());
        } catch (Exception e) {
            response.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }
    }

    public void loginForm(HttpRequest request, HttpResponse response) {
        View view = View.load("admin-login.html");
        view.putValue("page_title", "Admin Login - Blog Website");
        view.render(response);
    }

    public void dashboard(HttpRequest request, HttpResponse response) {
        if (!authenticateAdmin(request)) {
            response.addHeader("Location", "/admin/login");
            response.sendError(HttpStatusCode.REDIRECT_302_FOUND);
            return;
        }

        View view = View.load("admin-dashboard.html");
        view.putValue("page_title", "Admin Dashboard - Blog Website");
        view.render(response);
    }

    public void users(HttpRequest request, HttpResponse response) {
        if (!authenticateAdmin(request)) {
            response.addHeader("Location", "/admin/login");
            response.sendError(HttpStatusCode.REDIRECT_302_FOUND);
            return;
        }

        View view = View.load("admin-users.html");
        view.putValue("page_title", "User Management - Admin");
        view.render(response);
    }

    private String getAuthToken(HttpRequest request) {
        // Check Authorization header first (for API calls)
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring("Bearer ".length());
        }

        // Fall back to cookie (for server-rendered pages)
        return getCookie(request, "token");
    }

    private boolean authenticateAdmin(HttpRequest request) {
        String token = getAuthToken(request);
        if (token == null) {
            return false;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        return payload != null && payload.get("id") != null;
    }

    private String getCookie(HttpRequest request, String name) {
        String cookieHeader = request.getHeader("Cookie");
        if (cookieHeader == null) return null;

        String[] cookies = cookieHeader.split(";");
        for (String cookie : cookies) {
            cookie = cookie.trim();
            if (cookie.startsWith(name + "=")) {
                return cookie.substring(name.length() + 1);
            }
        }
        return null;
    }

    private Map<String, Object> parseJWTPayload(String token) {
        try {
            String payloadJson = JWT.getPayload(token);
            if (payloadJson == null) return null;

            Map<String, Object> payload = new HashMap<>();

            // Simple JSON parsing for id and username
            // Look for "id": followed by a number or quoted number
            String idPattern1 = "\"id\"\\s*:\\s*(\\d+)";
            String idPattern2 = "\"id\"\\s*:\\s*\"(\\d+)\"";

            java.util.regex.Pattern idRegex1 = java.util.regex.Pattern.compile(idPattern1);
            java.util.regex.Pattern idRegex2 = java.util.regex.Pattern.compile(idPattern2);

            java.util.regex.Matcher idMatcher1 = idRegex1.matcher(payloadJson);
            java.util.regex.Matcher idMatcher2 = idRegex2.matcher(payloadJson);

            if (idMatcher1.find()) {
                int id = Integer.parseInt(idMatcher1.group(1));
                payload.put("id", id);
            } else if (idMatcher2.find()) {
                int id = Integer.parseInt(idMatcher2.group(1));
                payload.put("id", id);
            }

            // Look for "username": followed by a quoted string
            String usernamePattern = "\"username\"\\s*:\\s*\"([^\"]+)\"";
            java.util.regex.Pattern usernameRegex = java.util.regex.Pattern.compile(usernamePattern);
            java.util.regex.Matcher usernameMatcher = usernameRegex.matcher(payloadJson);
            if (usernameMatcher.find()) {
                String username = usernameMatcher.group(1);
                payload.put("username", username);
            }

            return payload;
        } catch (Exception e) {
            System.err.println("Error parsing JWT payload: " + e.getMessage());
            return null;
        }
    }

    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
}
