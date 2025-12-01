package org.example.web_server.controller;

import io.ebean.DB;
import org.example.web_server.http.FileUpload;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.User;
import org.example.web_server.util.JWT;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserController {

    public void login(HttpRequest request, HttpResponse response) {
        String username = request.getBodyValue("username");
        String password = request.getBodyValue("password");

        User user = DB.find(User.class)
                .where()
                .eq("username", username)
                .and()
                .eq("password", password)
                .findOne();

        if (user == null) {
            response.sendText("Login failed");
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("id", user.getId());
        payload.put("username", user.getUsername());
        payload.put("exp", System.currentTimeMillis() + 3600_000);

        String token = JWT.createToken(payload);

        response.addHeader("Set-Cookie",
                "token=" + token + "; HttpOnly; Path=/; Max-Age=3600");

        String json =
                "{\n" +
                        "  \"message\": \"Login success\",\n" +
                        "  \"token\": \"" + token + "\",\n" +
                        "  \"id\": " + user.getId() + ",\n" +
                        "  \"username\": \"" + user.getUsername() + "\",\n" +
                        "  \"email\": \"" + user.getEmail() + "\"\n" +
                        "}";

        response.sendJson(json);
    }

    public void register(HttpRequest request, HttpResponse response) {
        String username = request.getBodyValue("username");
        String password = request.getBodyValue("password");
        String fname = request.getBodyValue("fname");
        String lname = request.getBodyValue("lname");
        String email = request.getBodyValue("email");

        User user = User.builder()
                .username(username)
                .password(password)
                .fname(fname)
                .lname(lname)
                .email(email)
                .build();

        DB.save(user);
        response.sendText("User registered successfully");
    }

    public void getUserInfo(HttpRequest request, HttpResponse response) {
        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        User user = DB.find(User.class, id);

        if (user == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        String json =
                "{\n" +
                        "  \"id\": " + user.getId() + ",\n" +
                        "  \"username\": \"" + user.getUsername() + "\",\n" +
                        "  \"fname\": \"" + user.getFname() + "\",\n" +
                        "  \"lname\": \"" + user.getLname() + "\",\n" +
                        "  \"email\": \"" + user.getEmail() + "\"\n" +
                        "}";

        response.sendJson(json);
    }

    public void getUsersInfo(HttpRequest request, HttpResponse response) {
        List<User> users = DB.find(User.class).findList();

        StringBuilder json = new StringBuilder("[");
        for (User u : users) {
            json.append("{")
                    .append("\"id\":").append(u.getId()).append(",")
                    .append("\"username\":\"").append(u.getUsername()).append("\",")
                    .append("\"fname\":\"").append(u.getFname()).append("\",")
                    .append("\"lname\":\"").append(u.getLname()).append("\",")
                    .append("\"email\":\"").append(u.getEmail()).append("\"")
                    .append("},");
        }

        if (!users.isEmpty()) {
            json.deleteCharAt(json.length() - 1);
        }

        json.append("]");

        response.sendJson(json.toString());
    }

    public void deleteUser(HttpRequest request, HttpResponse response) {
        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        User user = DB.find(User.class, id);

        if (user == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        DB.delete(user);
        response.sendText("User deleted successfully");
    }

    public void updateUser(HttpRequest request, HttpResponse response) {
        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        User user = DB.find(User.class, id);

        if (user == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        String username = request.getBodyValue("username");
        String fname = request.getBodyValue("fname");
        String lname = request.getBodyValue("lname");
        String email = request.getBodyValue("email");

        if (username != null) user.setUsername(username);
        if (fname != null) user.setFname(fname);
        if (lname != null) user.setLname(lname);
        if (email != null) user.setEmail(email);

        DB.update(user);

        response.sendText("User updated successfully");
    }

    public void updateUserAvatar(HttpRequest request, HttpResponse response) {
        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int id = Integer.parseInt(idStr);
        User user = DB.find(User.class, id);

        if (user == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        // Không có file upload → lỗi
        if (request.getMultipartBody().getFiles().isEmpty()) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        // Lấy file đầu tiên (hoặc bạn có thể dùng tên field, ví dụ "avatar")
        FileUpload file = request.getMultipartBody()
                .getFiles()
                .values()
                .stream()
                .findFirst()
                .orElse(null);

        if (file == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        // Tạo tên file
        String filename = "avatar_" + id + "_" + System.currentTimeMillis() + ".png";

        try {
            Files.write(Path.of("uploads/" + filename), file.getData());
        } catch (IOException e) {
            response.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
            return;
        }

        // Cập nhật avatar user
        user.setAvatarPath("uploads/" + filename);
        DB.update(user);

        String json =
                "{\n" +
                        "  \"message\": \"Avatar updated successfully\",\n" +
                        "  \"id\": " + user.getId() + ",\n" +
                        "  \"avatarPath\": \"" + user.getAvatarPath() + "\"\n" +
                        "}";

        response.sendJson(json);
    }
}

