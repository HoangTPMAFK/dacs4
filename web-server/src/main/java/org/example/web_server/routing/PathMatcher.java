package org.example.web_server.routing;

import java.util.HashMap;
import java.util.Map;

public class PathMatcher {

    public static boolean match(String routePath, String reqPath) {
        String[] routeParts = routePath.split("/");
        String[] reqParts   = reqPath.split("/");

        if (routeParts.length != reqParts.length)
            return false;

        for (int i = 0; i < routeParts.length; i++) {

            // dynamic param
            if (routeParts[i].startsWith(":"))
                continue;

            if (!routeParts[i].equals(reqParts[i]))
                return false;
        }

        return true;
    }

    public static Map<String, String> extractParams(String routePath, String reqPath) {

        String[] routeParts = routePath.split("/");
        String[] reqParts   = reqPath.split("/");

        Map<String, String> params = new HashMap<>();

        for (int i = 0; i < routeParts.length; i++) {
            if (routeParts[i].startsWith(":")) {
                String key = routeParts[i].substring(1);
                params.put(key, reqParts[i]);
            }
        }

        return params;
    }
}
