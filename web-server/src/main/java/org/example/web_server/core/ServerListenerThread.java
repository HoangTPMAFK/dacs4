package org.example.web_server.core;

import org.example.web_server.controller.BlogController;
import org.example.web_server.controller.CommentController;
import org.example.web_server.controller.HelloController;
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
        router.post("/login", UserController.class, "login", false);
        router.post("/register", UserController.class, "register", false);
        router.get("/user/:id", UserController.class, "getUserInfo");
        router.get("/users", UserController.class, "getUsersInfo", true);
        router.delete("/user/:id", UserController.class, "deleteUser", true);
        router.put("/user/:id", UserController.class, "updateUser", true);
        router.post("/user/:id/avatar", UserController.class, "updateUserAvatar", true);

        // Blog routes
        router.post("/blogs", BlogController.class, "createBlog", true);
        router.get("/blogs", BlogController.class, "findBlogs");
        router.get("/blogs/:id", BlogController.class, "getBlog");
        router.put("/blogs/:id", BlogController.class, "updateBlog", true);
        router.delete("/blogs/:id", BlogController.class, "deleteBlog", true);
        router.post("/blogs/:id/report", BlogController.class, "reportBlog", true);

        // Comment routes
        router.post("/comments", CommentController.class, "createComment", true);
        router.get("/blogs/:blog_id/comments", CommentController.class, "getComments");
        router.put("/comments/:id", CommentController.class, "updateComment", true);
        router.delete("/comments/:id", CommentController.class, "deleteComment", true);
        router.post("/comments/:id/report", CommentController.class, "reportComment", true);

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
