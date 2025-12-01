package org.example.web_server.httpserver.core.io;

import org.example.web_server.core.io.ReadFileException;
import org.example.web_server.core.io.WebRootHandler;
import org.example.web_server.core.io.WebRootNotFoundException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.FileNotFoundException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class WebRootHandlerTest {

    private WebRootHandler webRootHandler;
    private Method checkIfEndWithSlash;
    private Method checkIfProvidedRelativePathExists;

    @BeforeAll
    public void beforeClass() throws WebRootNotFoundException, NoSuchMethodException {
        webRootHandler = new WebRootHandler("WebRoot");
        Class<WebRootHandler> cls = WebRootHandler.class;
        checkIfEndWithSlash = cls.getDeclaredMethod("checkIfEndWithSlash", String.class);
        checkIfEndWithSlash.setAccessible(true);

        checkIfProvidedRelativePathExists = cls.getDeclaredMethod("checkIfProvidedRelativePathExists", String.class);
        checkIfProvidedRelativePathExists.setAccessible(true);
    }

    @Test
    void constructorGoodPath() {
        try {
            WebRootHandler webRootHandler = new WebRootHandler("/home/hoang/IdeaProjects/web-server/WebRoot/");
        } catch (WebRootNotFoundException e) {
            // TODO
            fail(e);
        }
    }

    @Test
    void constructorBadPath() {
        try {
            WebRootHandler webRootHandler = new WebRootHandler("/home/hoang/IdeaProjects/web-server1/WebRoot/");
            fail();
        } catch (WebRootNotFoundException e) {
            // TODO
        }
    }

    @Test
    void constructorGoodRelativePath() {
        try {
            WebRootHandler webRootHandler = new WebRootHandler("WebRoot/");
        } catch (WebRootNotFoundException e) {
            // TODO
            fail(e);
        }
    }

    @Test
    void constructorBadRelativePath() {
        try {
            WebRootHandler webRootHandler = new WebRootHandler("WebRoot2/");
            fail();
        } catch (WebRootNotFoundException e) {
            // TODO
        }
    }

    @Test
    void checkIfEndWithSlashFalse() {
        try {
            boolean result = (boolean) checkIfEndWithSlash.invoke(webRootHandler, "index.html");
            assertFalse(result);
        } catch (IllegalAccessException e) {
            fail(e);
        } catch (InvocationTargetException e) {
            fail(e);
        }
    }

    @Test
    void checkIfEndWithSlashTrue() {
        try {
            boolean result = (boolean) checkIfEndWithSlash.invoke(webRootHandler, "WebRoot/");
            assertTrue(result);
        } catch (IllegalAccessException e) {
            fail(e);
        } catch (InvocationTargetException e) {
            fail(e);
        }
    }

    @Test
    void testWebRootFilePathExist() {
        try {
            boolean result = (boolean) checkIfProvidedRelativePathExists.invoke(webRootHandler,"/index.html"
            );
            assertTrue(result);
        } catch (IllegalAccessException e) {
            fail(e);
        } catch (InvocationTargetException e) {
            fail(e);
        }
    }

    @Test
    void testGetFileMimeTypeText() {
        try {
            String mimeType = webRootHandler.getFileMimeType("/");
            assertEquals(mimeType, "text/html");
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void testGetFileMimeTypeImage() {
        try {
            String mimeType = webRootHandler.getFileMimeType("/img/Java-Logo.png");
            assertEquals(mimeType, "image/png");
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void testGetFileMimeTypeDefault() {
        try {
            String mimeType = webRootHandler.getFileMimeType("/img/python.ico");
            assertEquals(mimeType, "application/octet-stream");
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void testGetFileByteArrayData() {
        try {
            assertTrue(webRootHandler.getFileByArrayData("/").length > 0);
        } catch (FileNotFoundException | ReadFileException e) {
            fail(e);
        }
    }

    @Test
    void testGetFileByteArrayDataFileNotThere() {
        try {
            webRootHandler.getFileByArrayData("/test.html");
            fail();
        } catch (FileNotFoundException e) {
            // pass
        } catch (ReadFileException e) {
            fail(e);
        }
    }
}
