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
package org.openhab.binding.photoframe.internal;

import static org.openhab.binding.photoframe.internal.PhotoFrameBindingConstants.*;

import java.net.http.HttpClient;
import java.time.Duration;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.photoframe.internal.handler.DropboxBridgeHandler;
import org.openhab.binding.photoframe.internal.handler.PhotoFrameHandler;
import org.openhab.binding.photoframe.internal.servlet.FrameRequests;
import org.openhab.binding.photoframe.internal.servlet.ServletPublisher;
import org.openhab.core.auth.client.oauth2.OAuthFactory;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.net.HttpServiceUtil;
import org.openhab.core.net.NetworkAddressService;
import org.openhab.core.storage.Storage;
import org.openhab.core.storage.StorageService;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.binding.BaseThingHandlerFactory;
import org.openhab.core.thing.binding.ThingHandler;
import org.openhab.core.thing.binding.ThingHandlerFactory;
import org.osgi.framework.BundleContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Reference;

/**
 * The {@link PhotoFrameHandlerFactory} is responsible for creating things and thing
 * handlers. It also publishes the slideshow pages over HTTP.
 *
 * @author Pierrecinema - Initial contribution
 */
@NonNullByDefault
@Component(configurationPid = "binding.photoframe", service = ThingHandlerFactory.class)
public class PhotoFrameHandlerFactory extends BaseThingHandlerFactory {

    private static final int DEFAULT_PORT = 8080;
    private static final String TOKEN_STORAGE = "org.openhab.binding.photoframe.tokens";

    private final OAuthFactory oAuthFactory;
    private final NetworkAddressService networkAddressService;
    private final ItemRegistry itemRegistry;
    private final Storage<String> tokens;
    private final FrameRequests requests = new FrameRequests();
    private final ServletPublisher publisher;
    // The HTTP client of Java is the same in every openHAB version, unlike Jetty (9 up to openHAB 5.2, 12 from 5.3)
    private final HttpClient httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30)).build();

    @Activate
    public PhotoFrameHandlerFactory(BundleContext bundleContext, @Reference OAuthFactory oAuthFactory,
            @Reference NetworkAddressService networkAddressService, @Reference ItemRegistry itemRegistry,
            @Reference StorageService storageService) {
        this.oAuthFactory = oAuthFactory;
        this.networkAddressService = networkAddressService;
        this.itemRegistry = itemRegistry;
        this.tokens = storageService.getStorage(TOKEN_STORAGE);
        this.publisher = new ServletPublisher(bundleContext, requests, SERVLET_PATH);
        publisher.start();
    }

    @Deactivate
    public void deactivate() {
        publisher.stop();
        // close() would wait for a running download
        httpClient.shutdownNow();
    }

    @Override
    public boolean supportsThingType(ThingTypeUID thingTypeUID) {
        return SUPPORTED_THING_TYPES.contains(thingTypeUID);
    }

    @Override
    protected @Nullable ThingHandler createHandler(Thing thing) {
        ThingTypeUID thingTypeUID = thing.getThingTypeUID();

        if (THING_TYPE_DROPBOX.equals(thingTypeUID)) {
            return new DropboxBridgeHandler((Bridge) thing, oAuthFactory, httpClient);
        } else if (THING_TYPE_FRAME.equals(thingTypeUID)) {
            return new PhotoFrameHandler(thing, requests, itemRegistry, httpClient, tokens, this::defaultBaseUrl);
        }

        return null;
    }

    /**
     * Returns http://&lt;home network address&gt;:&lt;HTTP port&gt; of this openHAB instance; Docker network
     * addresses are skipped.
     */
    private String defaultBaseUrl() {
        String host = HostAddress.find(networkAddressService.getPrimaryIpv4HostAddress());
        int port = bundleContext != null ? HttpServiceUtil.getHttpServicePort(bundleContext) : -1;
        return "http://" + host + ":" + (port > 0 ? port : DEFAULT_PORT);
    }
}
