package org.example.web_server.http;

import java.io.File;
import java.util.HashMap;

public class MultipartBody {
    private HashMap<String, String> body;
    private HashMap<String, FileUpload> file;

    public MultipartBody() {
        this.body = new HashMap<>();
        this.file = new HashMap<>();
    }

    public HashMap<String, String> getBody() { return this.body; }

    public void addBody(String key, String value) { body.put(key, value); }

    public String getBodyContent(String key) { return body.get(key); }

    public void removeBody(String key) { body.remove(key); }

    public HashMap<String, FileUpload> getFiles() { return this.file; }

    public void addFile(String key, FileUpload value) { file.put(key, value); }

    public FileUpload getFileContent(String key) { return file.get(key); }

    public void removeFile(String key) { file.remove(key); }
}
