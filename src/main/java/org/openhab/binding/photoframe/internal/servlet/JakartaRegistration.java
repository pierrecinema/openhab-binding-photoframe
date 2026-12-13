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

import java.util.Hashtable;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;

import jakarta.servlet.Servlet;

/**
 * The {@link JakartaRegistration} registers the {@link JakartaFrameServlet} at the servlet whiteboard of openHAB 5.3
 * and later, like the official add-ons do.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
final class JakartaRegistration {

    private JakartaRegistration() {
    }

    static AutoCloseable register(BundleContext bundleContext, FrameRequests requests, String path) {
        Hashtable<String, Object> properties = new Hashtable<>();
        properties.put("osgi.http.whiteboard.servlet.name", path);
        properties.put("osgi.http.whiteboard.servlet.pattern", new String[] { path, path + "/*" });
        ServiceRegistration<Servlet> registration = bundleContext.registerService(Servlet.class,
                new JakartaFrameServlet(requests), properties);
        return registration::unregister;
    }
}
