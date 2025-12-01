package org.example.web_server.routing;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;
import org.example.web_server.util.JWT;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Router {

    private List<Route> routes = new ArrayList<>();

    public Router() {

    }
    public void get(String path, Class<?> controller, String methodName) {
        addRoute("GET", path, controller, methodName);
    }

    public void get(String path, Class<?> controller, String methodName, boolean enableAuthenticate) {
        addRoute("GET", path, controller, methodName, enableAuthenticate);
    }

    public void post(String path, Class<?> controller, String methodName) {
        addRoute("POST", path, controller, methodName);
    }

    public void post(String path, Class<?> controller, String methodName, boolean enableAuthenticate) {
        addRoute("POST", path, controller, methodName, enableAuthenticate);
    }

    public void put(String path, Class<?> controller, String methodName) {
        addRoute("PUT", path, controller, methodName);
    }

    public void put(String path, Class<?> controller, String methodName, boolean enableAuthenticate) {
        addRoute("PUT", path, controller, methodName, enableAuthenticate);
    }

    public void delete(String path, Class<?> controller, String methodName) {
        addRoute("DELETE", path, controller, methodName);
    }

    public void delete(String path, Class<?> controller, String methodName, boolean enableAuthenticate) {
        addRoute("DELETE", path, controller, methodName, enableAuthenticate);
    }

    public void patch(String path, Class<?> controller, String methodName) {
        addRoute("PATCH", path, controller, methodName);
    }

    public void patch(String path, Class<?> controller, String methodName, boolean enableAuthenticate) {
        addRoute("PATCH", path, controller, methodName, enableAuthenticate);
    }

    private void addRoute(String httpMethod, String path, Class<?> ctrlClass, String methodName) {
        try {
            Object ctrlInstance = ctrlClass.getDeclaredConstructor().newInstance();
            Method method = ctrlClass.getMethod(methodName, HttpRequest.class, HttpResponse.class);

            Route route = new Route(httpMethod, path, ctrlInstance, method);

            routes.add(route);

        } catch (Exception e) {
            throw new RuntimeException("Could not register route: " + path, e);
        }
    }

    private void addRoute(String httpMethod, String path, Class<?> ctrlClass, String methodName, boolean enableAuthenticate) {
        try {
            Object ctrlInstance = ctrlClass.getDeclaredConstructor().newInstance();
            Method method = ctrlClass.getMethod(methodName, HttpRequest.class, HttpResponse.class);

            Route route = new Route(httpMethod, path, ctrlInstance, method, enableAuthenticate);

            routes.add(route);

        } catch (Exception e) {
            throw new RuntimeException("Could not register route: " + path, e);
        }
    }

    public Route match(HttpRequest req) {
        if (req.getMethod() != null) {
            String reqMethod = req.getMethod().name();
            String reqPath   = req.getRequestTarget();

            for (Route r : routes) {
                if (!r.httpMethod.equals(reqMethod))
                    continue;

                if (PathMatcher.match(r.path, reqPath)) {
                    Map<String, String> params = PathMatcher.extractParams(r.path, reqPath);

                    for (Map.Entry<String, String> entry : params.entrySet()) {
                        req.addPathParam(entry.getKey(), entry.getValue());
                    }
                    return r;
                }
            }
            return null;
        }
        return null;
    }

    public void handle(HttpRequest req, HttpResponse res) {
        try {
            Route route = match(req);

            if (route == null) {
                res.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
                return;
            }

            if (route.enableAuthenticate) {
                String authHeader = req.getHeader("Authorization");
                if (authHeader == null || authHeader.isBlank() || !authHeader.startsWith("Bearer ")) {
                    res.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
                    return;
                }
                String token = authHeader.substring("Bearer ".length());
                boolean valid = JWT.verifyTokenWithExp(token);
                if (!valid) {
                    res.sendError(HttpStatusCode.CLIENT_ERROR_401_UNAUTHORIZED);
                    return;
                }
                route.controllerMethod.invoke(route.controllerInstance, req, res);
            } else {
                route.controllerMethod.invoke(route.controllerInstance, req, res);
            }

        } catch (Exception e) {
            e.printStackTrace();
            res.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }
    }
}