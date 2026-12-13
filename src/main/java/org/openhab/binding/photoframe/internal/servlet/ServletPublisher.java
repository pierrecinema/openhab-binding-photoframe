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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.osgi.framework.BundleContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link ServletPublisher} makes the {@link FrameRequests} reachable over HTTP, so that one JAR runs on every
 * openHAB 5.x:
 * <ul>
 * <li>openHAB up to 5.2 (Jetty 9): a {@code javax.servlet} servlet, registered at the OSGi HTTP service</li>
 * <li>openHAB 5.3 and later (Jetty 12): a {@code jakarta.servlet} servlet, registered at the servlet whiteboard</li>
 * </ul>
 * Both servlet APIs are optional imports. The classes that use one of them are only loaded when it exists.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
public class ServletPublisher {

    private final Logger logger = LoggerFactory.getLogger(ServletPublisher.class);
    private final BundleContext bundleContext;
    private final FrameRequests requests;
    private final String path;

    private @Nullable AutoCloseable jakartaRegistration;
    private @Nullable AutoCloseable javaxRegistration;

    public ServletPublisher(BundleContext bundleContext, FrameRequests requests, String path) {
        this.bundleContext = bundleContext;
        this.requests = requests;
        this.path = path;
    }

    public void start() {
        if (isAvailable("jakarta.servlet.http.HttpServlet")) {
            jakartaRegistration = JakartaRegistration.register(bundleContext, requests, path);
            logger.debug("Slideshow pages served with jakarta.servlet at {}", path);
        }
        if (isAvailable("javax.servlet.http.HttpServlet") && isAvailable("org.osgi.service.http.HttpService")) {
            javaxRegistration = JavaxRegistration.track(bundleContext, requests, path);
            logger.debug("Slideshow pages served with javax.servlet at {}", path);
        }
        if (jakartaRegistration == null && javaxRegistration == null) {
            logger.warn("No servlet API found, the slideshow pages at {} are not available", path);
        }
    }

    public void stop() {
        close(jakartaRegistration);
        close(javaxRegistration);
        jakartaRegistration = null;
        javaxRegistration = null;
    }

    private void close(@Nullable AutoCloseable registration) {
        if (registration != null) {
            try {
                registration.close();
            } catch (Exception e) {
                logger.debug("Cannot unregister the slideshow pages: {}", e.getMessage());
            }
        }
    }

    private boolean isAvailable(String className) {
        try {
            Class.forName(className, false, ServletPublisher.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
