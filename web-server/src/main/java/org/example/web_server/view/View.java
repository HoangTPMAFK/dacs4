package org.example.web_server.view;

import org.example.web_server.configuration.Configuration;
import org.example.web_server.configuration.ConfigurationManager;
import org.example.web_server.http.HttpResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class View {
    private Map<String, String> values;
    private Map<String, List<Map<String, String>>> loopData;
    private String templatePath;

    public View(String templatePath) {
        this.templatePath = templatePath;
        this.values = new HashMap<>();
        this.loopData = new HashMap<>();
    }

    public View putValue(String key, String value) {
        this.values.put(key, value != null ? value : "");
        return this;
    }

    public View putValue(String key, int value) {
        this.values.put(key, String.valueOf(value));
        return this;
    }

    public View putValue(String key, Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            this.values.put(key, "");
        } else {
            this.values.put(key, value.toString());
        }
        return this;
    }

    public String getValue(String key) {
        return this.values.getOrDefault(key, "");
    }

    public View putLoop(String loopName, List<Map<String, String>> data) {
        this.loopData.put(loopName, data);
        return this;
    }

    public List<Map<String, String>> getLoop(String loopName) {
        return this.loopData.getOrDefault(loopName, new ArrayList<>());
    }

    public void render(HttpResponse response) {
        try {
            Configuration config = ConfigurationManager.getInstance().getCurrentConfiguration();
            Path webrootPath = Paths.get(config.getWebroot());
            Path templateFile = webrootPath.resolve(templatePath);

            if (!Files.exists(templateFile)) {
                response.sendError(org.example.web_server.http.HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
                return;
            }

            String content = Files.readString(templateFile);

            // Process loops first
            content = processLoops(content);

            // Replace <%variable%> with values
            Pattern pattern = Pattern.compile("<%([^%>]+)%>");
            Matcher matcher = pattern.matcher(content);
            StringBuffer result = new StringBuffer();

            while (matcher.find()) {
                String key = matcher.group(1).trim();
                String replacement = values.getOrDefault(key, "");
                matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(result);

            response.sendHtml(result.toString());

        } catch (IOException e) {
            e.printStackTrace();
            response.sendError(org.example.web_server.http.HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }
    }

    
    private String processLoops(String content) {
        Pattern loopPattern = Pattern.compile("<%loop:([^%>]+)%>(.*?)<%endloop%>", Pattern.DOTALL);
        Matcher loopMatcher = loopPattern.matcher(content);
        StringBuffer result = new StringBuffer();

        while (loopMatcher.find()) {
            String loopName = loopMatcher.group(1).trim();
            String loopTemplate = loopMatcher.group(2);

            List<Map<String, String>> loopItems = loopData.get(loopName);
            if (loopItems == null || loopItems.isEmpty()) {
                loopMatcher.appendReplacement(result, "");
                continue;
            }

            StringBuilder loopResult = new StringBuilder();
            for (Map<String, String> item : loopItems) {
                String processedItem = loopTemplate;
                // Replace variables in the loop template
                Pattern varPattern = Pattern.compile("<%([^%>]+)%>");
                Matcher varMatcher = varPattern.matcher(processedItem);
                StringBuffer itemResult = new StringBuffer();

                while (varMatcher.find()) {
                    String varName = varMatcher.group(1).trim();
                    String replacement = "";

                    // Check if it's a loop variable (contains the loop name)
                    if (varName.startsWith(loopName + "_")) {
                        String fieldName = varName.substring(loopName.length() + 1);
                        replacement = item.getOrDefault(fieldName, "");
                    } else {
                        // Regular variable
                        replacement = values.getOrDefault(varName, "");
                    }

                    varMatcher.appendReplacement(itemResult, Matcher.quoteReplacement(replacement));
                }
                varMatcher.appendTail(itemResult);
                loopResult.append(itemResult.toString());
            }

            loopMatcher.appendReplacement(result, Matcher.quoteReplacement(loopResult.toString()));
        }

        loopMatcher.appendTail(result);
        return result.toString();
    }

    // Static helper methods
    public static View load(String templatePath) {
        return new View(templatePath);
    }
}
