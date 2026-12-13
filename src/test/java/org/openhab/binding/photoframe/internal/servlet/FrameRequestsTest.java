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

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link FrameRequests}.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
class FrameRequestsTest {

    private final FrameRequests requests = new FrameRequests();

    @BeforeEach
    void registerFrame() {
        requests.register("living", new FrameEndpoint() {
            @Override
            public boolean isValidToken(@Nullable String token) {
                return "secret".equals(token);
            }

            @Override
            public String stateJson() {
                return "{\"seq\":1}";
            }

            @Override
            public @Nullable Path image(String key) {
                return null;
            }
        });
    }

    @Test
    void pageNeedsTheToken() throws Exception {
        assertEquals(403, request("/living/", null).status);
        assertEquals(403, request("/living/", "wrong").status);

        FakeExchange page = request("/living/", "secret");
        assertEquals(200, page.status);
        assertEquals("text/html; charset=UTF-8", page.contentType);
        assertTrue(page.text().contains("<html"), "the slideshow page is sent");
    }

    @Test
    void stateIsJson() throws Exception {
        FakeExchange state = request("/living/state", "secret");
        assertEquals("application/json; charset=UTF-8", state.contentType);
        assertEquals("{\"seq\":1}", state.text());
        assertEquals("no-store", state.headers.get("Cache-Control"));
    }

    @Test
    void addressWithoutSlashIsRedirected() throws Exception {
        FakeExchange exchange = request("/living", "secret");
        assertEquals("/photoframe/living/?token=secret", exchange.redirect);
    }

    @Test
    void unknownAddressesAreNotFound() throws Exception {
        assertEquals(404, request("/kitchen/", "secret").status);
        assertEquals(404, request(null, "secret").status);
        assertEquals(404, request("/living/image/../../etc.jpg", "secret").status);
        assertEquals(404, request("/living/image/0123456789abcdef0123456789abcdef.jpg", "secret").status);
    }

    private FakeExchange request(@Nullable String pathInfo, @Nullable String token) throws Exception {
        FakeExchange exchange = new FakeExchange(pathInfo, token);
        requests.handle(exchange);
        return exchange;
    }

    private static class FakeExchange implements FrameRequests.Exchange {
        private final @Nullable String pathInfo;
        private final @Nullable String token;
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final Map<String, String> headers = new HashMap<>();
        int status = 200;
        @Nullable
        String contentType;
        @Nullable
        String redirect;

        FakeExchange(@Nullable String pathInfo, @Nullable String token) {
            this.pathInfo = pathInfo;
            this.token = token;
        }

        String text() {
            return out.toString(StandardCharsets.UTF_8);
        }

        @Override
        public @Nullable String pathInfo() {
            return pathInfo;
        }

        @Override
        public @Nullable String parameter(String name) {
            return "token".equals(name) ? token : null;
        }

        @Override
        public @Nullable String queryString() {
            return token != null ? "token=" + token : null;
        }

        @Override
        public String requestUri() {
            return "/photoframe" + (pathInfo != null ? pathInfo : "");
        }

        @Override
        public void sendError(int status, @Nullable String message) {
            this.status = status;
        }

        @Override
        public void sendRedirect(String location) {
            this.status = 302;
            this.redirect = location;
        }

        @Override
        public void contentType(String contentType) {
            this.contentType = contentType;
        }

        @Override
        public void header(String name, String value) {
            headers.put(name, value);
        }

        @Override
        public void contentLength(long length) {
        }

        @Override
        public OutputStream body() {
            return out;
        }
    }
}
