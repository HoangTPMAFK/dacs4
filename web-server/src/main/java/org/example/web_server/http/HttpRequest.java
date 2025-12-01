package org.example.web_server.http;

import java.util.HashMap;
import java.util.Set;

public class HttpRequest extends HttpMessage{

    private HttpMethod method;
    private String requestTarget;
    private String originalHttpVersion;
    private HttpVersion bestCompatibleHttpVersion;
    private HashMap<String, String> headers = new HashMap<>();
    private HashMap<String, String> parameters = new HashMap<>();
    private HashMap<String, String> pathParams = new HashMap<>();
    private HashMap<String, String> body = new HashMap<>();
    private MultipartBody multipartBody = new MultipartBody();

    public HttpRequest() {

    }

    public HttpMethod getMethod() {
        return method;
    }

    public void setMethod(String methodName) throws HttpParsingException {
        for (HttpMethod method: HttpMethod.values()) {
            if (methodName.equals(method.name())) {
                this.method = HttpMethod.valueOf(methodName);
                return;
            }
        }
        throw new HttpParsingException(
                HttpStatusCode.SERVER_ERROR_501_NOT_IMPLEMENTED
        );
    }

    public String getRequestTarget() {
        return requestTarget;
    }

    public void setRequestTarget(String requestTarget) throws HttpParsingException {
        if (requestTarget == null || requestTarget.isBlank()) {
            throw new HttpParsingException(
                    HttpStatusCode.CLIENT_ERROR_400_BAD_REQUEST
            );
        }
        this.requestTarget = requestTarget;
    }

    public HttpVersion getHttpVersion() {
        return bestCompatibleHttpVersion;
    }

    public void setHttpVersion(String originalHttpVersion) throws BadHttpVersionException, HttpParsingException {
        this.originalHttpVersion = originalHttpVersion;
        this.bestCompatibleHttpVersion = HttpVersion.getBestCompatibleVersion(this.originalHttpVersion);
        if (this.bestCompatibleHttpVersion == null) {
            throw new HttpParsingException(HttpStatusCode.SERVER_ERROR_505_HTTP_VERSION_NOT_SUPPORTED);
        }
    }

    public void addHeader(String headerName, String headerField) {
        headers.put(headerName, headerField);
    }

    public void removeHeader(String headerName) {
        headers.remove(headerName);
    }

    public Set<String> getHeaderNames() {
        return headers.keySet();
    }

    public String getHeader(String headerName) {
        return headers.get(headerName);
    }

    public void addBodyContent(String key, String value) { body.put(key, value); }

    public void removeBodyContent(String key) { body.remove(key); }

    public Set<String> getBodyKeys() { return body.keySet(); }

    public String getBodyValue(String key) {
        return body.get(key);
    }

    public void addParameter(String param, String value) { parameters.put(param, value); }

    public void removeParameter(String param) { parameters.remove(param); }

    public Set<String> getParametersKeys() { return parameters.keySet(); }

    public String getParameterValue(String param) { return parameters.get(param); }

    public void addPathParam(String key, String value) { pathParams.put(key, value); }

    public Set<String> getParams() { return pathParams.keySet(); }

    public String getPathParam(String key) { return pathParams.get(key); }

    public void deletePathParam(String key) { pathParams.remove(key); }

    public void setMultipartBody (MultipartBody multipartBody) {
        this.multipartBody = multipartBody;
    }

    public MultipartBody getMultipartBody() { return this.multipartBody; }

}
