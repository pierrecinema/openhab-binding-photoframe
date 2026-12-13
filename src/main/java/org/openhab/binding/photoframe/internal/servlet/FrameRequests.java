/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.photoframe.internal.servlet;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link FrameRequests} answer the requests for the slideshow pages of all photo frames:
 * <ul>
 * <li>{@code /photoframe/<thing id>/?token=…} – the slideshow page</li>
 * <li>{@code /photoframe/<thing id>/state?token=…} – current state as JSON, polled by the page</li>
 * <li>{@code /photoframe/<thing id>/image/<key>.jpg?token=…} – a display-ready picture</li>
 * </ul>
 * Every request needs the token of the frame, so that not everybody in the network can see the pictures.
 * <p>
 * The answers do not depend on a servlet API: openHAB up to 5.2 serves them with {@code javax.servlet}, openHAB 5.3
 * and later with {@code jakarta.servlet}. A small servlet for each API passes the requests on to this class.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
public class FrameRequests {

    static final int NOT_FOUND = 404;
    static final int FORBIDDEN = 403;
    static final int INTERNAL_ERROR = 500;

    private static final Pattern IMAGE_KEY = Pattern.compile("[0-9a-f]{32}");
    private static final String PAGE_RESOURCE = "/web/slideshow.html";

    /**
     * One request and its answer, independent of the servlet API.
     */
    public interface Exchange {
        @Nullable
        String pathInfo();

        @Nullable
        String parameter(String name);

        @Nullable
        String queryString();

        String requestUri();

        void sendError(int status, @Nullable String message) throws IOException;

        void sendRedirect(String location) throws IOException;

        void contentType(String contentType);

        void header(String name, String value);

        void contentLength(long length);

        OutputStream body() throws IOException;
    }

    private final Logger logger = LoggerFactory.getLogger(FrameRequests.class);
    private final Map<String, FrameEndpoint> frames = new ConcurrentHashMap<>();
    private final String page;

    public FrameRequests() {
        this.page = loadPage();
    }

    public void register(String thingId, FrameEndpoint frame) {
        frames.put(thingId, frame);
    }

    public void unregister(String thingId, FrameEndpoint frame) {
        frames.remove(thingId, frame);
    }

    public void handle(Exchange exchange) throws IOException {
        String path = exchange.pathInfo();
        String[] parts = path == null ? new String[0] : path.substring(1).split("/", 3);
        if (parts.length == 0 || parts[0].isEmpty()) {
            exchange.sendError(NOT_FOUND, null);
            return;
        }
        FrameEndpoint frame = frames.get(parts[0]);
        if (frame == null) {
            exchange.sendError(NOT_FOUND, "Unknown photo frame");
            return;
        }
        if (!frame.isValidToken(exchange.parameter("token"))) {
            exchange.sendError(FORBIDDEN, "Invalid or missing token");
            return;
        }

        String action = parts.length > 1 ? parts[1] : null;
        if (action == null) {
            // Relative addresses of the page need a trailing slash
            String query = exchange.queryString();
            exchange.sendRedirect(exchange.requestUri() + "/" + (query != null ? "?" + query : ""));
        } else if (action.isEmpty()) {
            send(exchange, "text/html; charset=UTF-8", page);
        } else if ("state".equals(action)) {
            send(exchange, "application/json; charset=UTF-8", frame.stateJson());
        } else if ("image".equals(action) && parts.length == 3) {
            sendImage(exchange, frame, parts[2]);
        } else {
            exchange.sendError(NOT_FOUND, null);
        }
    }

    private void sendImage(Exchange exchange, FrameEndpoint frame, String fileName) throws IOException {
        String key = fileName.endsWith(".jpg") ? fileName.substring(0, fileName.length() - 4) : fileName;
        if (!IMAGE_KEY.matcher(key).matches()) {
            exchange.sendError(NOT_FOUND, null);
            return;
        }
        Path file;
        try {
            file = frame.image(key);
        } catch (Exception e) {
            logger.debug("Cannot prepare picture {}: {}", key, e.getMessage());
            exchange.sendError(INTERNAL_ERROR, "Picture cannot be shown");
            return;
        }
        if (file == null) {
            exchange.sendError(NOT_FOUND, null);
            return;
        }
        exchange.contentType("image/jpeg");
        exchange.contentLength(Files.size(file));
        // The key changes when the picture changes, so the browser may keep it.
        exchange.header("Cache-Control", "private, max-age=86400");
        Files.copy(file, exchange.body());
    }

    private static void send(Exchange exchange, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.contentType(contentType);
        exchange.header("Cache-Control", "no-store");
        exchange.contentLength(bytes.length);
        exchange.body().write(bytes);
    }

    private static String loadPage() {
        try (InputStream in = FrameRequests.class.getResourceAsStream(PAGE_RESOURCE)) {
            if (in == null) {
                return "<!doctype html><title>Photoframe</title><p>Slideshow page missing";
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "<!doctype html><title>Photoframe</title><p>Slideshow page cannot be loaded";
        }
    }
}
