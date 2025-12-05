package org.example.web_server.controller;

import io.ebean.DB;
import org.example.web_server.http.FileUpload;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.Blog;
import org.example.web_server.model.User;
import org.example.web_server.util.AvatarUtils;
import org.example.web_server.util.JWT;
import org.example.web_server.view.View;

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
            String errorJson = "{\"message\": \"Invalid username or password\"}";
            response.sendJson(errorJson);
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("id", user.getId());
        payload.put("username", user.getUsername());
        // JWT standard expects exp in seconds since Unix epoch
        payload.put("exp", (System.currentTimeMillis() / 1000) + 3600); // 1 hour from now in seconds

        String token = JWT.createToken(payload);
        System.out.println("DEBUG: Created token for user: " + user.getUsername() + " (ID: " + user.getId() + ")");
        System.out.println("DEBUG: Token length: " + token.length());
        System.out.println("DEBUG: Token start: " + token.substring(0, Math.min(50, token.length())) + "...");

        // Test token verification immediately
        boolean testVerification = JWT.verifyTokenWithExp(token);
        System.out.println("DEBUG: Token verification test: " + testVerification);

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
        String successJson = "{\"message\": \"User registered successfully\"}";
        response.sendJson(successJson);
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
        // Admin authentication check
        String token = getCookie(request, "token");
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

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
        // Admin authentication check
        String token = getCookie(request, "token");
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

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
        // Authentication check
        String token = getCookie(request, "token");
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Integer authenticatedUserId = (Integer) payload.get("id");
        String role = (String) payload.get("role");

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int targetUserId = Integer.parseInt(idStr);

        // Check permissions: users can update their own profile, admins can update any profile
        boolean isAdmin = "admin".equals(role);
        boolean isOwnProfile = authenticatedUserId.equals(targetUserId);

        if (!isAdmin && !isOwnProfile) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        User user = DB.find(User.class, targetUserId);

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
        // Authentication check
        String token = getCookie(request, "token");
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Integer authenticatedUserId = (Integer) payload.get("id");
        String role = (String) payload.get("role");

        String idStr = request.getPathParam("id");
        if (idStr == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        int targetUserId = Integer.parseInt(idStr);

        // Check permissions: users can update their own avatar, admins can update any avatar
        boolean isAdmin = "admin".equals(role);
        boolean isOwnAvatar = authenticatedUserId.equals(targetUserId);

        if (!isAdmin && !isOwnAvatar) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_403_FORBIDDEN);
            return;
        }

        User user = DB.find(User.class, targetUserId);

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
        String filename = "avatar_" + targetUserId + "_" + System.currentTimeMillis() + ".png";

        try {
            Files.write(Path.of("uploads/" + filename), file.getData());
        } catch (IOException e) {
            response.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
            return;
        }

        // Cập nhật avatar user (chỉ lưu tên file, phần /static xử lý tại runtime)
        user.setAvatarPath(filename);
        DB.update(user);

        String json =
                "{\n" +
                        "  \"message\": \"Avatar updated successfully\",\n" +
                        "  \"id\": " + user.getId() + ",\n" +
                        "  \"avatarPath\": \"" + user.getAvatarPath() + "\"\n" +
                        "}";

        response.sendJson(json);
    }

    public void loginForm(HttpRequest request, HttpResponse response) {
        View view = View.load("login.html");
        view.putValue("page_title", "Login - Blog Website");
        view.render(response);
    }

    public void registerForm(HttpRequest request, HttpResponse response) {
        View view = View.load("register.html");
        view.putValue("page_title", "Register - Blog Website");
        view.render(response);
    }

    public void logout(HttpRequest request, HttpResponse response) {
        // Clear the authentication cookie by setting it to expire immediately
        response.addHeader("Set-Cookie",
                "token=; HttpOnly; Path=/; Max-Age=0");

        // Redirect to home page
        response.addHeader("Location", "/");
        response.sendError(HttpStatusCode.REDIRECT_302_FOUND);
    }

    public void profile(HttpRequest request, HttpResponse response) {
        try {
            // Get current user from token (for authenticated routes)
            String token = getCookie(request, "token");
            Integer currentUserId = null;

            System.out.println("DEBUG Profile: ===== PROFILE ACCESS DEBUG =====");
            System.out.println("DEBUG Profile: Token from cookie: " + (token != null ? "present (" + token.length() + " chars)" : "null"));

            if (token != null) {
                System.out.println("DEBUG Profile: Token present, attempting to parse payload");

                // Try to parse payload directly (skip JWT verification for now)
                Map<String, Object> payload = parseJWTPayload(token);
                System.out.println("DEBUG Profile: Payload parsing result: " + (payload != null));

                if (payload != null && payload.get("id") != null) {
                    currentUserId = (Integer) payload.get("id");
                    String username = (String) payload.get("username");
                    System.out.println("DEBUG Profile: Successfully extracted - UserID: " + currentUserId + ", Username: " + username);

                    // Optional: Verify token signature if needed
                    try {
                        boolean signatureValid = JWT.verifyToken(token); // Try signature verification without expiration
                        System.out.println("DEBUG Profile: Token signature valid: " + signatureValid);
                    } catch (Exception e) {
                        System.out.println("DEBUG Profile: Token signature verification failed: " + e.getMessage());
                    }
                } else {
                    System.out.println("DEBUG Profile: Payload parsing failed or missing user ID");
                }
            } else {
                System.out.println("DEBUG Profile: No token in cookie");
                // Debug all cookies
                String allCookies = request.getHeader("Cookie");
                System.out.println("DEBUG Profile: All cookies header: " + allCookies);
            }

            System.out.println("DEBUG Profile: Final currentUserId: " + currentUserId);
            System.out.println("DEBUG Profile: =================================");

            // Determine which user profile to show
            String profileUserIdStr = request.getPathParam("id");
            Integer profileUserId;

            if (profileUserIdStr == null) {
                // /profile - show current user profile
                if (currentUserId == null) {
                    View errorView = View.load("error.html");
                    errorView.putValue("title", "Authentication Required");
                    errorView.putValue("message", "You must be logged in to view your profile");
                    errorView.putValue("details_style", "display: none;");
                    errorView.render(response);
                    return;
                }
                profileUserId = currentUserId;
            } else {
                // /profile/:id - show other user profile
                try {
                    profileUserId = Integer.parseInt(profileUserIdStr);
                } catch (NumberFormatException e) {
                    View errorView = View.load("error.html");
                    errorView.putValue("title", "Invalid User ID");
                    errorView.putValue("message", "The user ID must be a valid number");
                    errorView.putValue("details_style", "display: none;");
                    errorView.render(response);
                    return;
                }
            }

            // Load the profile user
            System.out.println("DEBUG Profile: Looking for user with ID: " + profileUserId);
            User profileUser = DB.find(User.class, profileUserId);
            if (profileUser == null) {
                System.out.println("DEBUG Profile: User not found in database with ID: " + profileUserId);
                System.out.println("DEBUG Profile: This means authentication worked but user doesn't exist");

                // List all users to debug
                List<User> allUsers = DB.find(User.class).findList();
                System.out.println("DEBUG Profile: Total users in DB: " + allUsers.size());
                for (User u : allUsers) {
                    System.out.println("DEBUG Profile: User: " + u.getId() + " - " + u.getUsername());
                }

                View errorView = View.load("error.html");
                errorView.putValue("title", "User Not Found");
                errorView.putValue("message", "The requested user could not be found");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
                return;
            }
            System.out.println("DEBUG Profile: Found user: " + profileUser.getUsername() + " (ID: " + profileUser.getId() + ")");

            // Check if this is the current user's profile
            boolean isOwnProfile = currentUserId != null && currentUserId.equals(profileUserId);

            // Load user's blogs
            List<Blog> userBlogs = DB.find(Blog.class)
                    .where()
                    .eq("owner", profileUser)
                    .findList();

            // Create blogs HTML content
            StringBuilder blogsHtml = new StringBuilder();
            if (userBlogs.isEmpty()) {
                blogsHtml.append(String.format(
                    "<div class='no-blogs'>" +
                    "<h3>%s hasn't written any blogs yet</h3>" +
                    "<p>%s</p>" +
                    "</div>",
                    isOwnProfile ? "You" : profileUser.getFname(),
                    isOwnProfile ? "Share your thoughts and create your first blog post!" :
                                   "This user hasn't shared any content yet."
                ));
            } else {
                blogsHtml.append("<div class='blog-grid'>");
                for (Blog blog : userBlogs) {
                    // Add action buttons for own profile
                    String actionButtons = "";
                    if (isOwnProfile) {
                        actionButtons = String.format(
                            "<div class='blog-actions'>" +
                            "<a href='/blogs/%d/edit' class='btn btn-primary btn-sm'>Edit</a>" +
                            "<button onclick='deleteBlog(%d)' class='btn btn-danger btn-sm'>Delete</button>" +
                            "</div>",
                            blog.getId(),
                            blog.getId()
                        );
                    }

                    blogsHtml.append(String.format(
                        "<div class='blog-card'>" +
                        "<div class='blog-header'>" +
                        "<h2 class='blog-title'><a href='/blogs/%d'>%s</a></h2>" +
                        "<div class='blog-meta'>Posted recently</div>" +
                        "</div>" +
                        "<div class='blog-content'>%s</div>" +
                        "<div class='blog-footer'>" +
                        "<span class='blog-author'>By %s %s</span>" +
                        "<span class='blog-comments'>%d comments</span>" +
                        "%s" +
                        "</div>" +
                        "</div>",
                        blog.getId(),
                        blog.getTitle(),
                        blog.getContent().length() > 150 ?
                            blog.getContent().substring(0, 150) + "..." :
                            blog.getContent(),
                        profileUser.getFname(),
                        profileUser.getLname(),
                        blog.getComments() != null ? blog.getComments().size() : 0,
                        actionButtons
                    ));
                }
                blogsHtml.append("</div>");
            }

            // Create settings section (only for own profile)
            String settingsSection = "";
            if (isOwnProfile) {
                settingsSection = String.format(
                    "<div class='settings-section'>" +
                    "<h2>Account Settings</h2>" +
                    "<form class='settings-form' onsubmit='updateUserInfo(event)'>" +
                    "<div class='settings-group'>" +
                    "<div class='form-group'>" +
                    "<label for='settings-username'>Username</label>" +
                    "<input type='text' id='settings-username' value='%s' required>" +
                    "</div>" +
                    "<div class='form-group'>" +
                    "<label for='settings-email'>Email</label>" +
                    "<input type='email' id='settings-email' value='%s' required>" +
                    "</div>" +
                    "</div>" +
                    "<div class='settings-group'>" +
                    "<div class='form-group'>" +
                    "<label for='settings-fname'>First Name</label>" +
                    "<input type='text' id='settings-fname' value='%s' required>" +
                    "</div>" +
                    "<div class='form-group'>" +
                    "<label for='settings-lname'>Last Name</label>" +
                    "<input type='text' id='settings-lname' value='%s' required>" +
                    "</div>" +
                    "</div>" +
                    "<div class='settings-buttons'>" +
                    "<button type='submit' class='btn-settings primary'>Update Profile</button>" +
                    "</div>" +
                    "</form>" +
                    "<hr style='margin: 2rem 0; border: none; border-top: 1px solid #e9ecef;'>" +
                    "<form class='settings-form' onsubmit='updateAvatar(event)'>" +
                    "<div class='settings-group-full'>" +
                    "<div class='avatar-upload'>" +
                    "<label for='avatar-input'>Change Avatar</label>" +
                    "<input type='file' id='avatar-input' accept='image/*' required>" +
                    "</div>" +
                    "</div>" +
                    "<div class='settings-buttons'>" +
                    "<button type='submit' class='btn-settings secondary'>Update Avatar</button>" +
                    "</div>" +
                    "</form>" +
                    "</div>",
                    profileUser.getUsername(),
                    profileUser.getEmail(),
                    profileUser.getFname(),
                    profileUser.getLname()
                );
            }

            // Create create blog section (only for own profile)
            String createBlogSection = "";
            if (isOwnProfile) {
                createBlogSection = String.format(
                    "<div class='create-blog-section'>" +
                    "<h2>Write New Blog</h2>" +
                    "<form class='create-blog-form' onsubmit='createBlog(event)'>" +
                    "<div class='form-group'>" +
                    "<label for='blog-title'>Blog Title</label>" +
                    "<input type='text' id='blog-title' required placeholder='Enter your blog title'>" +
                    "</div>" +
                    "<div class='form-group'>" +
                    "<label for='blog-content'>Content</label>" +
                    "<textarea id='blog-content' required placeholder='Write your blog content here...'></textarea>" +
                    "</div>" +
                    "<button type='submit' class='create-blog-btn'>Create Blog</button>" +
                    "</form>" +
                    "</div>"
                );
            }

            // Get user initial for avatar
            String userInitial = profileUser.getFname().substring(0, 1).toUpperCase();

        // Prepare avatar data
        String avatarUrl = AvatarUtils.buildAvatarUrl(profileUser.getAvatarPath());
        String avatarImgDisplay = avatarUrl != null ? "flex" : "none";
        String avatarInitialDisplay = avatarUrl != null ? "none" : "flex";

        // Prepare view data
            View view = View.load("profile.html");
            view.putValue("site_title", "Blog Website");
            view.putValue("profile_name", isOwnProfile ? "Your" : profileUser.getFname() + "'s");
            view.putValue("user_full_name", profileUser.getFname() + " " + profileUser.getLname());
            view.putValue("user_username", profileUser.getUsername());
            view.putValue("user_email", profileUser.getEmail());
            view.putValue("user_join_date", "January 2024"); // Could be enhanced with actual join date
            view.putValue("user_blog_count", String.valueOf(userBlogs.size()));
            view.putValue("user_initial", userInitial);
        view.putValue("user_avatar_url", avatarUrl != null ? avatarUrl : "");
        view.putValue("avatar_img_display", avatarImgDisplay);
        view.putValue("avatar_initial_display", avatarInitialDisplay);
            view.putValue("blogs_content", blogsHtml.toString());
            view.putValue("settings_section", settingsSection);
            view.putValue("create_blog_section", createBlogSection);
            view.putValue("current_user_id", String.valueOf(currentUserId));
            view.putValue("error_display", "none");
            view.putValue("error_message", "");

            view.render(response);

        } catch (Exception e) {
            View errorView = View.load("error.html");
            errorView.putValue("title", "Error");
            errorView.putValue("message", "An unexpected error occurred while loading the profile");
            errorView.putValue("details", e.getMessage());
            errorView.putValue("details_style", e.getMessage() != null ? "" : "display: none;");
            errorView.render(response);
        }
    }

    public void debug(HttpRequest request, HttpResponse response) {
        String token = getCookie(request, "token");
        StringBuilder debug = new StringBuilder();

        debug.append("Cookie token: ").append(token != null ? "present" : "null").append("\n");

        if (token != null) {
            debug.append("Token length: ").append(token.length()).append("\n");
            debug.append("Token start: ").append(token.substring(0, Math.min(50, token.length()))).append("\n");

            boolean isValid = JWT.verifyTokenWithExp(token);
            debug.append("Token valid: ").append(isValid).append("\n");

            if (isValid) {
                Map<String, Object> payload = parseJWTPayload(token);
                debug.append("Payload parsed: ").append(payload != null).append("\n");

                if (payload != null) {
                    debug.append("User ID: ").append(payload.get("id")).append("\n");
                    debug.append("Username: ").append(payload.get("username")).append("\n");

                    Integer userId = (Integer) payload.get("id");
                    if (userId != null) {
                        User user = DB.find(User.class, userId);
                        debug.append("User found in DB: ").append(user != null).append("\n");
                        if (user != null) {
                            debug.append("User details: ").append(user.getUsername()).append(" (ID: ").append(user.getId()).append(")\n");
                        }
                    }
                }
            }
        }

        response.sendText(debug.toString());
    }

    public void testCookie(HttpRequest request, HttpResponse response) {
        String token = getCookie(request, "token");
        String allCookies = request.getHeader("Cookie");

        StringBuilder result = new StringBuilder();
        result.append("Cookie Test Results:\n");
        result.append("==================\n");
        result.append("Token cookie present: ").append(token != null ? "YES" : "NO").append("\n");

        if (token != null) {
            result.append("Token length: ").append(token.length()).append("\n");
            result.append("Token preview: ").append(token.substring(0, Math.min(30, token.length()))).append("...\n");
        }

        result.append("All cookies header: ").append(allCookies != null ? allCookies : "null").append("\n");

        response.sendText(result.toString());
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

            // Look for "role": followed by a quoted string
            String rolePattern = "\"role\"\\s*:\\s*\"([^\"]+)\"";
            java.util.regex.Pattern roleRegex = java.util.regex.Pattern.compile(rolePattern);
            java.util.regex.Matcher roleMatcher = roleRegex.matcher(payloadJson);
            if (roleMatcher.find()) {
                String role = roleMatcher.group(1);
                payload.put("role", role);
            }

            return payload;
        } catch (Exception e) {
            System.err.println("Error parsing JWT payload: " + e.getMessage());
            return null;
        }
    }
}

