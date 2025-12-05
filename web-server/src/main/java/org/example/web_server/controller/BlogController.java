package org.example.web_server.controller;

import io.ebean.DB;
import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.model.Blog;
import org.example.web_server.model.Comment;
import org.example.web_server.model.ReportedBlog;
import org.example.web_server.model.User;
import org.example.web_server.util.AvatarUtils;
import org.example.web_server.util.JWT;
import org.example.web_server.view.View;

import java.util.ArrayList;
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
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        // Try to parse payload directly (consistent with profile method)
        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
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
            View errorView = View.load("error.html");
            errorView.putValue("title", "Invalid Request");
            errorView.putValue("message", "Blog ID is required");
            errorView.putValue("details_style", "display: none;");
            errorView.render(response);
            return;
        }

        try {
        int id = Integer.parseInt(idStr);
        Blog blog = DB.find(Blog.class, id);

        if (blog == null) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Blog Not Found");
                errorView.putValue("message", "The requested blog could not be found.");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
            return;
        }

            // Check if request wants JSON or HTML
            String accept = request.getHeader("Accept");
            if (accept != null && accept.contains("application/json")) {
                // Return JSON for API calls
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
            } else {
                // Return HTML view for browser access
                List<Comment> comments = DB.find(Comment.class)
                        .where()
                        .eq("blog", blog)
                        .findList();

                StringBuilder commentsHtml = new StringBuilder();
                if (comments.isEmpty()) {
                    commentsHtml.append("<div class='no-comments'>No comments yet. Be the first to comment!</div>");
                } else {
                    commentsHtml.append("<div class='comments-section'>");
                    for (Comment comment : comments) {
                        commentsHtml.append(String.format(
                            "<div class='comment'>" +
                            "<div class='comment-author'>%s %s (@%s)</div>" +
                            "<div class='comment-content'>%s</div>" +
                            "<div class='comment-actions'>" +
                            "<button onclick='deleteComment(%d)' class='btn btn-danger'>Delete</button>" +
                            "</div>" +
                            "</div>",
                            comment.getOwner().getFname(),
                            comment.getOwner().getLname(),
                            comment.getOwner().getUsername(),
                            comment.getContent(),
                            comment.getId()
                        ));
                    }
                    commentsHtml.append("</div>");
                }

                    // Check authentication for conditional report buttons
                String token = getCookie(request, "token");
                boolean isAuthenticated = false;
                if (token != null) {
                    Map<String, Object> payload = parseJWTPayload(token);
                    if (payload != null && payload.get("id") != null) {
                        isAuthenticated = true;
                    }
                }

                // Create comments HTML for template
                StringBuilder commentsHtmlTemplate = new StringBuilder();
                if (comments.isEmpty()) {
                    commentsHtmlTemplate.append("<div class=\"no-comments\">No comments yet. Be the first to comment!</div>");
                } else {
                    for (Comment comment : comments) {
                        String reportButton = isAuthenticated ?
                            String.format("<div class=\"comment-actions\">" +
                                         "<button onclick=\"reportComment(%d)\" class=\"btn btn-danger\">Report</button>" +
                                         "</div>", comment.getId()) : "";

                        commentsHtmlTemplate.append(String.format(
                            "<div class=\"comment\">" +
                            "<div class=\"comment-author\">%s %s (@%s)</div>" +
                            "<div class=\"comment-content\">%s</div>" +
                            "<div class=\"comment-meta\">Posted recently</div>" +
                            "%s" +
                            "</div>",
                            comment.getOwner().getFname(),
                            comment.getOwner().getLname(),
                            comment.getOwner().getUsername(),
                            comment.getContent(),
                            reportButton
                        ));
                    }
                }

                View view = View.load("blog-detail.html");
                view.putValue("site_title", "Blog Website");
                view.putValue("blog_id", blog.getId());
                view.putValue("blog_title", blog.getTitle());
                view.putValue("blog_content", blog.getContent());
                String blogAuthorName = blog.getOwner().getFname() + " " + blog.getOwner().getLname();
                String initialSource = blog.getOwner().getFname();
                if (initialSource == null || initialSource.isBlank()) {
                    initialSource = blog.getOwner().getUsername();
                }
                String blogAuthorInitial = (initialSource != null && !initialSource.isBlank())
                        ? initialSource.substring(0, 1).toUpperCase()
                        : "?";
                String blogAuthorAvatarUrl = AvatarUtils.buildAvatarUrl(blog.getOwner().getAvatarPath());
                String blogAvatarImgDisplay = blogAuthorAvatarUrl != null ? "block" : "none";
                String blogAvatarInitialDisplay = blogAuthorAvatarUrl != null ? "none" : "flex";

                view.putValue("blog_author", blogAuthorName);
                view.putValue("blog_comments_count", blog.getComments() != null ? blog.getComments().size() : 0);
                view.putValue("blog_author_avatar_url", blogAuthorAvatarUrl != null ? blogAuthorAvatarUrl : "");
                view.putValue("blog_avatar_img_display", blogAvatarImgDisplay);
                view.putValue("blog_avatar_initial_display", blogAvatarInitialDisplay);
                view.putValue("blog_author_initial", blogAuthorInitial);
                view.putValue("blog_author_username", blog.getOwner().getUsername());
                view.putValue("comments_html", commentsHtmlTemplate.toString());
                view.render(response);
            }
        } catch (NumberFormatException e) {
            View errorView = View.load("error.html");
            errorView.putValue("title", "Invalid Blog ID");
            errorView.putValue("message", "The blog ID must be a valid number");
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

    public void deleteBlog(HttpRequest request, HttpResponse response) {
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
        if (token == null) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
            return;
        }

        Map<String, Object> payload = parseJWTPayload(token);
        if (payload == null || payload.get("id") == null) {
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

        // Check if request wants JSON (for AJAX calls) or HTML (for direct browser access)
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("application/json")) {
            // Return JSON for API calls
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
        } else {
            // Return HTML view for browser access
            StringBuilder blogsHtml = new StringBuilder();

            if (blogs.isEmpty()) {
                blogsHtml.append("<div class='no-blogs'><h2>No blogs found</h2><p>Be the first to create a blog post!</p></div>");
            } else {
                blogsHtml.append("<div class='blog-grid'>");
                for (Blog blog : blogs) {
                    blogsHtml.append(String.format(
                        "<div class='blog-card'>" +
                        "<h2 class='blog-title'><a href='/blogs/%d'>%s</a></h2>" +
                        "<div class='blog-content'>%s</div>" +
                        "<div class='blog-meta'>" +
                        "<span class='blog-author'>By %s %s</span>" +
                        "<span class='blog-comments'>%d comments</span>" +
                        "</div>" +
                        "</div>",
                        blog.getId(),
                        blog.getTitle(),
                        blog.getContent().length() > 200 ?
                            blog.getContent().substring(0, 200) + "..." :
                            blog.getContent(),
                        blog.getOwner().getFname(),
                        blog.getOwner().getLname(),
                        blog.getComments() != null ? blog.getComments().size() : 0
                    ));
                }
                blogsHtml.append("</div>");
            }

            View view = View.load("blog-list.html");
            view.putValue("page_title", "All Blogs");
            view.putValue("site_title", "Blog Website");
            view.putValue("content", blogsHtml.toString());
            view.render(response);
        }
    }

    public void reportBlog(HttpRequest request, HttpResponse response) {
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

    public void home(HttpRequest request, HttpResponse response) {
        // Check authentication for conditional UI elements
        String token = getCookie(request, "token");
        boolean isAuthenticated = false;

        if (token != null) {
            Map<String, Object> payload = parseJWTPayload(token);
            if (payload != null && payload.get("id") != null) {
                isAuthenticated = true;
            }
        }

        List<Blog> blogs = DB.find(Blog.class).findList();

        // Check if request wants JSON or HTML
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("application/json")) {
            // Return JSON for API calls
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
        } else {
            // Return HTML view with loop for browser access
            View view = View.load("index.html");

            // Set authentication-based buttons
            String authButtons;
            if (isAuthenticated) {
                authButtons = "<a href=\"/profile\" class=\"btn\">My Profile</a>" +
                             "<a href=\"/logout\" class=\"btn secondary\">Logout</a>";
            } else {
                authButtons = "<a href=\"login\" class=\"btn\">Login</a>" +
                             "<a href=\"register\" class=\"btn secondary\">Register</a>";
            }

            // Set basic page data
            view.putValue("page_title", "Blog Website - Home");
            view.putValue("site_title", "Welcome to Blog Website");
            view.putValue("site_description", "Share your thoughts, connect with others, and explore amazing content");
            view.putValue("footer_text", "© 2024 Blog Website. Built with Java and modern web technologies");
            view.putValue("auth_buttons", authButtons);

            if (blogs.isEmpty()) {
                view.putValue("no_blogs_message",
                    "<div class='no-blogs'>" +
                    "<h2>No blogs yet!</h2>" +
                    "<p>Be the first to share your thoughts and create amazing content.</p>" +
                    "</div>");
            } else {
                // Create loop data for blogs
                List<Map<String, String>> blogLoopData = new ArrayList<>();
                for (Blog blog : blogs) {
                    Map<String, String> blogData = new HashMap<>();
                    blogData.put("id", String.valueOf(blog.getId()));
                    blogData.put("title", blog.getTitle());
                    blogData.put("content", blog.getContent().length() > 200 ?
                        blog.getContent().substring(0, 200) + "..." :
                        blog.getContent());
                    blogData.put("author", blog.getOwner().getFname() + " " + blog.getOwner().getLname());
                    blogData.put("date", "recently"); // You could format actual dates here
                    blogData.put("comments", String.valueOf(
                        blog.getComments() != null ? blog.getComments().size() : 0));
                    blogLoopData.add(blogData);
                }

                view.putLoop("blog", blogLoopData);
                view.putValue("no_blogs_message", ""); // Clear the no blogs message
            }

            view.render(response);
        }
    }

    public void editBlogView(HttpRequest request, HttpResponse response) {
        try {
            // Check authentication
            String token = getCookie(request, "token");
            if (token == null) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Authentication Required");
                errorView.putValue("message", "You must be logged in to edit blogs");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
                return;
            }

            Map<String, Object> payload = parseJWTPayload(token);
            if (payload == null || payload.get("id") == null) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Authentication Required");
                errorView.putValue("message", "You must be logged in to edit blogs");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
                return;
            }

            Integer currentUserId = (Integer) payload.get("id");

            // Get blog ID from path
            String idStr = request.getPathParam("id");
            if (idStr == null) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Invalid Request");
                errorView.putValue("message", "Blog ID is required");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
                return;
            }

            try {
                int blogId = Integer.parseInt(idStr);
                Blog blog = DB.find(Blog.class, blogId);

                if (blog == null) {
                    View errorView = View.load("error.html");
                    errorView.putValue("title", "Blog Not Found");
                    errorView.putValue("message", "The blog you are trying to edit does not exist");
                    errorView.putValue("details_style", "display: none;");
                    errorView.render(response);
                    return;
                }

                // Check if user owns the blog
                if (blog.getOwner().getId() != (currentUserId)) {
                    View errorView = View.load("error.html");
                    errorView.putValue("title", "Access Denied");
                    errorView.putValue("message", "You can only edit your own blogs");
                    errorView.putValue("details_style", "display: none;");
                    errorView.render(response);
                    return;
                }

                // Render edit form with blog data
                View view = View.load("edit-blog.html");
                view.putValue("site_title", "Blog Website");
                view.putValue("page_title", "Edit Blog - " + blog.getTitle());
                view.putValue("blog_id", String.valueOf(blog.getId()));
                view.putValue("blog_title", blog.getTitle());
                view.putValue("blog_content", blog.getContent());
                view.putValue("blog_author", blog.getOwner().getFname() + " " + blog.getOwner().getLname());
                view.putValue("blog_date", "Recently"); // Could be enhanced with actual date
                view.putValue("error_display", "none");
                view.putValue("error_message", "");

                view.render(response);

            } catch (NumberFormatException e) {
                View errorView = View.load("error.html");
                errorView.putValue("title", "Invalid Blog ID");
                errorView.putValue("message", "The blog ID must be a valid number");
                errorView.putValue("details_style", "display: none;");
                errorView.render(response);
            }

        } catch (Exception e) {
            View errorView = View.load("error.html");
            errorView.putValue("title", "Error");
            errorView.putValue("message", "An unexpected error occurred while loading the edit form");
            errorView.putValue("details", e.getMessage());
            errorView.putValue("details_style", e.getMessage() != null ? "" : "display: none;");
            errorView.render(response);
        }
    }
}
