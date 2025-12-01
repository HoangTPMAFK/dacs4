package org.example.web_server.configuration;

public class HttpConfigrationException extends RuntimeException {
    public HttpConfigrationException() {
        super();
    }

    public HttpConfigrationException(String message, Throwable cause) {
        super(message, cause);
    }

    public HttpConfigrationException(Throwable cause) {
        super(cause);
    }

    protected HttpConfigrationException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }

    public HttpConfigrationException(String message) {
        super(message);
    }
}
