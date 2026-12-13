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

import javax.servlet.ServletException;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;
import org.osgi.service.http.HttpService;
import org.osgi.service.http.NamespaceException;
import org.osgi.util.tracker.ServiceTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link JavaxRegistration} registers the {@link JavaxFrameServlet} at the OSGi HTTP service of openHAB up to
 * 5.2. The service is tracked, because it may start after the binding.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
final class JavaxRegistration extends ServiceTracker<HttpService, HttpService> {

    private final Logger logger = LoggerFactory.getLogger(JavaxRegistration.class);
    private final FrameRequests requests;
    private final String path;

    private JavaxRegistration(BundleContext bundleContext, FrameRequests requests, String path) {
        super(bundleContext, HttpService.class, null);
        this.requests = requests;
        this.path = path;
    }

    static AutoCloseable track(BundleContext bundleContext, FrameRequests requests, String path) {
        JavaxRegistration registration = new JavaxRegistration(bundleContext, requests, path);
        registration.open();
        return registration::close;
    }

    @Override
    public HttpService addingService(@Nullable ServiceReference<HttpService> reference) {
        HttpService httpService = super.addingService(reference);
        try {
            httpService.registerServlet(path, new JavaxFrameServlet(requests), null, null);
        } catch (ServletException | NamespaceException e) {
            logger.warn("Cannot register the photo frame servlet at {}: {}", path, e.getMessage());
        }
        return httpService;
    }

    @Override
    public void removedService(@Nullable ServiceReference<HttpService> reference, HttpService httpService) {
        try {
            httpService.unregister(path);
        } catch (IllegalArgumentException e) {
            // not registered
        }
        super.removedService(reference, httpService);
    }
}
