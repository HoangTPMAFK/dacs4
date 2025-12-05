package org.example.web_server.controller;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.http.HttpStatusCode;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class StaticController {

    public void serveFile(HttpRequest request, HttpResponse response) {
        String filePath = request.getPathParam("filepath");

        if (filePath == null || filePath.isEmpty()) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        // Security check: prevent directory traversal attacks
        if (filePath.contains("..") || filePath.contains("\\") || filePath.startsWith("/")) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST);
            return;
        }

        // Try to find file in uploads folder first
        Path uploadPath = Paths.get("uploads", filePath);
        Path webRootPath = Paths.get("WebRoot", filePath);

        File file = null;
        Path resolvedPath = null;

        if (Files.exists(uploadPath) && Files.isRegularFile(uploadPath)) {
            file = uploadPath.toFile();
            resolvedPath = uploadPath;
        } else if (Files.exists(webRootPath) && Files.isRegularFile(webRootPath)) {
            file = webRootPath.toFile();
            resolvedPath = webRootPath;
        }

        if (file == null || !file.exists()) {
            response.sendError(HttpStatusCode.CLIENT_ERROR_404_NOT_FOUND);
            return;
        }

        try {
            // Determine MIME type based on file extension
            String contentType = getContentType(filePath);

            // Read file content
            byte[] fileContent = Files.readAllBytes(resolvedPath);

            // Send file content
            response.sendBytes(fileContent, contentType);

        } catch (IOException e) {
            response.sendError(HttpStatusCode.SERVER_ERROR_500_INTERNAL_SERVER_ERROR);
        }
    }

    private String getContentType(String filePath) {
        String lowerPath = filePath.toLowerCase();

        if (lowerPath.endsWith(".png")) {
            return "image/png";
        } else if (lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg")) {
            return "image/jpeg";
        } else if (lowerPath.endsWith(".gif")) {
            return "image/gif";
        } else if (lowerPath.endsWith(".bmp")) {
            return "image/bmp";
        } else if (lowerPath.endsWith(".webp")) {
            return "image/webp";
        } else if (lowerPath.endsWith(".svg")) {
            return "image/svg+xml";
        } else if (lowerPath.endsWith(".ico")) {
            return "image/x-icon";
        } else {
            // Default to binary data
            return "application/octet-stream";
        }
    }
}
