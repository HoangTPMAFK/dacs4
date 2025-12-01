package org.example.web_server.controller;

import io.ebean.DB;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.Blog;
import org.example.web_server.model.Comment;
import org.example.web_server.model.ReportedComment;
import org.example.web_server.model.User;
import org.example.web_server.util.JWT;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CommentController {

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

    public void createComment(HttpRequest request, HttpResponse response) {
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

        String blogIdStr = request.getBodyValue("blog_id");
        String content = request.getBodyValue("content");

        if (blogIdStr == null || content == null || content.trim().isEmpty()) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int blogId = Integer.parseInt(blogIdStr);
        Blog blog = DB.find(Blog.class, blogId);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        Comment comment = Comment.builder()
                .content(content)
                .owner(owner)
                .blog(blog)
                .build();

        DB.save(comment);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Comment created successfully\",\n" +
                "  \"id\": %d,\n" +
                "  \"content\": \"%s\",\n" +
                "  \"blog_id\": %d,\n" +
                "  \"owner_id\": %d\n" +
                "}",
                comment.getId(), comment.getContent(), blog.getId(), owner.getId()
        );

        response.sendJson(json);
    }

    public void updateComment(HttpRequest request, HttpResponse response) {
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
        Comment comment = DB.find(Comment.class, id);

        if (comment == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if user owns the comment
        if (comment.getOwner().getId() != userId) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        String content = request.getBodyValue("content");

        if (content != null && !content.trim().isEmpty()) {
            comment.setContent(content);
        }

        DB.update(comment);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Comment updated successfully\",\n" +
                "  \"id\": %d,\n" +
                "  \"content\": \"%s\"\n" +
                "}",
                comment.getId(), comment.getContent()
        );

        response.sendJson(json);
    }

    public void deleteComment(HttpRequest request, HttpResponse response) {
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
        Comment comment = DB.find(Comment.class, id);

        if (comment == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if user owns the comment
        if (comment.getOwner().getId() != userId) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        DB.delete(comment);
        response.sendText("Comment deleted successfully");
    }

    public void getComments(HttpRequest request, HttpResponse response) {
        String blogIdStr = request.getPathParam("blog_id");
        if (blogIdStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int blogId = Integer.parseInt(blogIdStr);
        Blog blog = DB.find(Blog.class, blogId);

        if (blog == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        List<Comment> comments = DB.find(Comment.class)
                .where()
                .eq("blog", blog)
                .findList();

        StringBuilder json = new StringBuilder("[");
        for (Comment comment : comments) {
            json.append(String.format(
                    "{\n" +
                    "    \"id\": %d,\n" +
                    "    \"content\": \"%s\",\n" +
                    "    \"owner\": {\n" +
                    "      \"id\": %d,\n" +
                    "      \"username\": \"%s\",\n" +
                    "      \"fname\": \"%s\",\n" +
                    "      \"lname\": \"%s\",\n" +
                    "      \"email\": \"%s\"\n" +
                    "    },\n" +
                    "    \"blog_id\": %d\n" +
                    "  },",
                    comment.getId(),
                    comment.getContent(),
                    comment.getOwner().getId(),
                    comment.getOwner().getUsername(),
                    comment.getOwner().getFname(),
                    comment.getOwner().getLname(),
                    comment.getOwner().getEmail(),
                    comment.getBlog().getId()
            ));
        }

        if (!comments.isEmpty()) {
            json.deleteCharAt(json.length() - 1); // Remove last comma
        }

        json.append("]");

        response.sendJson(json.toString());
    }

    public void reportComment(HttpRequest request, HttpResponse response) {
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
        Comment comment = DB.find(Comment.class, id);

        if (comment == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Check if already reported
        ReportedComment existingReport = DB.find(ReportedComment.class)
                .where()
                .eq("comment", comment)
                .findOne();

        if (existingReport != null) {
            response.sendText("Comment already reported");
            return;
        }

        ReportedComment report = ReportedComment.builder()
                .comment(comment)
                .build();

        DB.save(report);

        String json = String.format(
                "{\n" +
                "  \"message\": \"Comment reported successfully\",\n" +
                "  \"report_id\": %d,\n" +
                "  \"comment_id\": %d\n" +
                "}",
                report.getId(), comment.getId()
        );

        response.sendJson(json);
    }
}
