package org.example.web_server.routing;

import java.lang.reflect.Method;

public class Route {

    public String httpMethod;              // GET / POST / ...
    public String path;                   // "/user/:id"
    public Object controllerInstance;     // new UserController()
    public Method controllerMethod;       // UserController.show()
    public boolean enableAuthenticate;

    public Route(String httpMethod, String path, Object controllerInstance, Method controllerMethod) {
        this.httpMethod = httpMethod;
        this.path = path;
        this.controllerInstance = controllerInstance;
        this.controllerMethod = controllerMethod;
        this.enableAuthenticate = true;
    }

    public Route(String httpMethod, String path, Object controllerInstance, Method controllerMethod, boolean enableAuthenticate) {
        this.httpMethod = httpMethod;
        this.path = path;
        this.controllerInstance = controllerInstance;
        this.controllerMethod = controllerMethod;
        this.enableAuthenticate = enableAuthenticate;
    }
}
