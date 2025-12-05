package org.example.web_server.core;

import org.example.web_server.controller.AdminController;
import org.example.web_server.controller.BlogController;
import org.example.web_server.controller.CommentController;
import org.example.web_server.controller.HelloController;
import org.example.web_server.controller.StaticController;
import org.example.web_server.controller.UserController;
import org.example.web_server.routing.Router;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ServerListenerThread extends Thread {
    private int port;
    private String webroot;
    private ServerSocket serverSocket;
    private Router router;
    private final static Logger logger = LoggerFactory.getLogger(ServerListenerThread.class);

    public ServerListenerThread(int port, String webroot)  throws IOException {
        this.port = port;
        this.webroot = webroot;
        this.serverSocket = new ServerSocket(this.port);
        this.router = new Router();
    }

    @Override
    public void run() {
        Socket socket = null;

        // Hello routes
        router.get("/hello", HelloController.class, "hello", false);

        // User routes
        router.get("/login", UserController.class, "loginForm", false);
        router.post("/login", UserController.class, "login", false);
        router.get("/register", UserController.class, "registerForm", false);
        router.post("/register", UserController.class, "register", false);
        router.get("/profile", UserController.class, "profile", false);
        router.get("/profile/:id", UserController.class, "profile", false);
        router.get("/logout", UserController.class, "logout", false);
        router.get("/debug", UserController.class, "debug", false);
        router.get("/test-cookie", UserController.class, "testCookie", false);
        router.get("/user/:id", UserController.class, "getUserInfo");
        router.get("/users", UserController.class, "getUsersInfo", false);
        router.delete("/user/:id", UserController.class, "deleteUser", false);
        router.put("/user/:id", UserController.class, "updateUser", false);
        router.post("/user/:id/avatar", UserController.class, "updateUserAvatar", false);

        // Blog routes
        router.get("/", BlogController.class, "home", false); // Home page with all blogs
        router.post("/blogs", BlogController.class, "createBlog", false);
        router.get("/blogs", BlogController.class, "findBlogs"); // Returns HTML or JSON based on Accept header
        router.get("/blogs/:id", BlogController.class, "getBlog", false); // Returns HTML or JSON based on Accept header
        router.get("/blogs/:id/edit", BlogController.class, "editBlogView", false); // Edit blog form
        router.put("/blogs/:id", BlogController.class, "updateBlog", false);
        router.delete("/blogs/:id", BlogController.class, "deleteBlog", false);
        router.post("/blogs/:id/report", BlogController.class, "reportBlog", true);

        // Comment routes
        router.post("/comments", CommentController.class, "createComment", false);
        router.get("/blogs/:blog_id/comments", CommentController.class, "getComments");
        router.put("/comments/:id", CommentController.class, "updateComment", false);
        router.delete("/comments/:id", CommentController.class, "deleteComment", false);
        router.post("/comments/:id/report", CommentController.class, "reportComment", false);

        // Admin routes
        router.get("/admin/login", AdminController.class, "loginForm", false);
        router.post("/admin/login", AdminController.class, "login", false);
        router.get("/admin/dashboard", AdminController.class, "dashboard", false);
        router.get("/admin/users", AdminController.class, "users", false);
        router.get("/admin/reported-blogs", AdminController.class, "getReportedBlogs", false);
        router.get("/admin/reported-comments", AdminController.class, "getReportedComments", false);
        router.get("/admin/:id", AdminController.class, "getAdminInfo", false);

        // Static file serving
        router.get("/static/:filepath", StaticController.class, "serveFile", false);

        try {
            while (serverSocket.isBound() && !serverSocket.isClosed()) {
                socket = this.serverSocket.accept();

                logger.info("Connection accepted: " + socket.getInetAddress());
                HttpConnectionWokerThread wokerThread = new HttpConnectionWokerThread(socket, router);
                wokerThread.start();
            }
            serverSocket.close();
        } catch (IOException e) {
            logger.error("Problem with setting socket", e);
        } finally {
            if (serverSocket != null) {
                try {
                    serverSocket.close();
                } catch (IOException e) {

                }
            }
        }
    }
}
