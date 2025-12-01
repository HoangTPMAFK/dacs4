package org.example.web_server.controller;

import io.ebean.DB;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.Blog;
import org.example.web_server.model.ReportedBlog;
import org.example.web_server.model.User;
import org.example.web_server.util.JWT;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BlogController {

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

            // Simple JSON parsing for id and username (you might want to use a proper JSON library)
            String idKey = "\"id\":";
            int idPos = payloadJson.indexOf(idKey);
            if (idPos != -1) {
                int idStart = idPos + idKey.length();
                int idEnd = payloadJson.indexOf(",", idStart);
                if (idEnd == -1) idEnd = payloadJson.indexOf("}", idStart);
                String idStr = payloadJson.substring(idStart, idEnd).trim();
                payload.put("id", Integer.parseInt(idStr));
            }

            String usernameKey = "\"username\":\"";
            int usernamePos = payloadJson.indexOf(usernameKey);
            if (usernamePos != -1) {
                int usernameStart = usernamePos + usernameKey.length();
                int usernameEnd = payloadJson.indexOf("\"", usernameStart);
                String username = payloadJson.substring(usernameStart, usernameEnd);
                payload.put("username", username);
            }

            return payload;
        } catch (Exception e) {
            return null;
        }
    }

    public void createBlog(HttpRequest request, HttpResponse response) {
        // Get token from cookie
        String token = getCookie(request, "token");
        if (token == null || !JWT.verifyTokenWithExp(token)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Integer userId = (Integer) payload.get("id");
        User owner = DB.find(User.class, userId);
        if (owner == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        String title = request.getBodyValue("title");
        String content = request.getBodyValue("content");

        if (title == null || title.trim().isEmpty() || content == null || content.trim().isEmpty()) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        Blog blog = Blog.builder()
                .title(title)
                .content(content)
                .owner(owner)
                .build();

        DB.save(blog);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Blog created successfully\",\n" +
                "  \"id\": %d,\n" +
                "  \"title\": \"%s\",\n" +
                "  \"content\": \"%s\",\n" +
                "  \"owner_id\": %d\n" +
                "}",
                blog.getId(), blog.getTitle(), blog.getContent(), owner.getId()
        );

        response.sendJson(json);
    }

    public void getBlog(HttpRequest request, HttpResponse response) {
        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        Blog blog = DB.find(Blog.class, id);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        String json = String.format(
                "{\n" +
                "  \"id\": %d,\n" +
                "  \"title\": \"%s\",\n" +
                "  \"content\": \"%s\",\n" +
                "  \"owner\": {\n" +
                "    \"id\": %d,\n" +
                "    \"username\": \"%s\",\n" +
                "    \"fname\": \"%s\",\n" +
                "    \"lname\": \"%s\",\n" +
                "    \"email\": \"%s\"\n" +
                "  },\n" +
                "  \"comments_count\": %d\n" +
                "}",
                blog.getId(),
                blog.getTitle(),
                blog.getContent(),
                blog.getOwner().getId(),
                blog.getOwner().getUsername(),
                blog.getOwner().getFname(),
                blog.getOwner().getLname(),
                blog.getOwner().getEmail(),
                blog.getComments() != null ? blog.getComments().size() : 0
        );

        response.sendJson(json);
    }

    public void deleteBlog(HttpRequest request, HttpResponse response) {
        String token = getCookie(request, "token");
        if (token == null || !JWT.verifyTokenWithExp(token)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Integer userId = (Integer) payload.get("id");

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        Blog blog = DB.find(Blog.class, id);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if user owns the blog
        if (blog.getOwner().getId() != userId) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        DB.delete(blog);
        response.sendText("Blog deleted successfully");
    }

    public void updateBlog(HttpRequest request, HttpResponse response) {
        String token = getCookie(request, "token");
        if (token == null || !JWT.verifyTokenWithExp(token)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Integer userId = (Integer) payload.get("id");

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        Blog blog = DB.find(Blog.class, id);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if user owns the blog
        if (blog.getOwner().getId() != userId) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        String title = request.getBodyValue("title");
        String content = request.getBodyValue("content");

        if (title != null && !title.trim().isEmpty()) {
            blog.setTitle(title);
        }
        if (content != null && !content.trim().isEmpty()) {
            blog.setContent(content);
        }

        DB.update(blog);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Blog updated successfully\",\n" +
                "  \"id\": %d,\n" +
                "  \"title\": \"%s\",\n" +
                "  \"content\": \"%s\"\n" +
                "}",
                blog.getId(), blog.getTitle(), blog.getContent()
        );

        response.sendJson(json);
    }

    public void findBlogs(HttpRequest request, HttpResponse response) {
        List<Blog> blogs = DB.find(Blog.class).findList();

        StringBuilder json = new StringBuilder("[");
        for (Blog blog : blogs) {
            json.append(String.format(
                    "{\n" +
                    "    \"id\": %d,\n" +
                    "    \"title\": \"%s\",\n" +
                    "    \"content\": \"%s\",\n" +
                    "    \"owner\": {\n" +
                    "      \"id\": %d,\n" +
                    "      \"username\": \"%s\",\n" +
                    "      \"fname\": \"%s\",\n" +
                    "      \"lname\": \"%s\",\n" +
                    "      \"email\": \"%s\"\n" +
                    "    },\n" +
                    "    \"comments_count\": %d\n" +
                    "  },",
                    blog.getId(),
                    blog.getTitle(),
                    blog.getContent(),
                    blog.getOwner().getId(),
                    blog.getOwner().getUsername(),
                    blog.getOwner().getFname(),
                    blog.getOwner().getLname(),
                    blog.getOwner().getEmail(),
                    blog.getComments() != null ? blog.getComments().size() : 0
            ));
        }

        if (!blogs.isEmpty()) {
            json.deleteCharAt(json.length() - 1); // Remove last comma
        }

        json.append("]");

        response.sendJson(json.toString());
    }

    public void reportBlog(HttpRequest request, HttpResponse response) {
        String token = getCookie(request, "token");
        if (token == null || !JWT.verifyTokenWithExp(token)) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        Blog blog = DB.find(Blog.class, id);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if already reported
        ReportedBlog existingReport = DB.find(ReportedBlog.class)
                .where()
                .eq("blog", blog)
                .findOne();

        if (existingReport != null) {
            response.sendText("Blog already reported");
            return;
        }

        ReportedBlog report = ReportedBlog.builder()
                .blog(blog)
                .build();

        DB.save(report);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Blog reported successfully\",\n" +
                "  \"report_id\": %d,\n" +
                "  \"blog_id\": %d\n" +
                "}",
                report.getId(), blog.getId()
        );

        response.sendJson(json);
    }
}
