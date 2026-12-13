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
import java.io.OutputStream;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The {@link JakartaFrameServlet} passes the requests of openHAB 5.3 and later ({@code jakarta.servlet}) on to the
 * {@link FrameRequests}. Only {@link ServletPublisher} loads this class, and only when {@code jakarta.servlet} exists.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
class JakartaFrameServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final transient FrameRequests requests;

    JakartaFrameServlet(FrameRequests requests) {
        this.requests = requests;
    }

    @Override
    protected void doGet(@Nullable HttpServletRequest req, @Nullable HttpServletResponse resp) throws IOException {
        if (req == null || resp == null) {
            return;
        }
        requests.handle(new FrameRequests.Exchange() {
            @Override
            public @Nullable String pathInfo() {
                return req.getPathInfo();
            }

            @Override
            public @Nullable String parameter(String name) {
                return req.getParameter(name);
            }

            @Override
            public @Nullable String queryString() {
                return req.getQueryString();
            }

            @Override
            public String requestUri() {
                String uri = req.getRequestURI();
                return uri != null ? uri : "";
            }

            @Override
            public void sendError(int status, @Nullable String message) throws IOException {
                if (message != null) {
                    resp.sendError(status, message);
                } else {
                    resp.sendError(status);
                }
            }

            @Override
            public void sendRedirect(String location) throws IOException {
                resp.sendRedirect(location);
            }

            @Override
            public void contentType(String contentType) {
                resp.setContentType(contentType);
            }

            @Override
            public void header(String name, String value) {
                resp.setHeader(name, value);
            }

            @Override
            public void contentLength(long length) {
                resp.setContentLengthLong(length);
            }

            @Override
            public OutputStream body() throws IOException {
                return resp.getOutputStream();
            }
        });
    }
}
