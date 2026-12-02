/**
 *  Copyright 2026 Martynas Jusevičius <martynas@atomgraph.com>
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */
package com.atomgraph.client.filter.request;

import com.atomgraph.client.MediaTypes;
import java.io.ByteArrayInputStream;
import java.net.URI;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Request;
import jakarta.ws.rs.core.Response;
import org.glassfish.jersey.client.ClientConfig;
import org.glassfish.jersey.internal.MapPropertiesDelegate;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.glassfish.jersey.test.TestProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Conditional requests against the proxy. The proxy answers with validators of its own - an ETag hashed from the parsed
 * graph or results - so a client revalidating its cached copy sends that ETag back. When it still matches, the answer is
 * 304 Not Modified; anything else must carry a body. A 200 without one is what a browser shows as a blank page.
 *
 * @author Martynas Jusevičius {@literal <martynas@atomgraph.com>}
 */
public class ProxyRequestFilterPreconditionsTest extends JerseyTest
{

    private ProxyRequestFilter filter;
    private ContainerRequest current;

    /** The upstream: a graph, a SELECT result set and an ASK result, each with ETags of its own */
    @Path("/")
    public static class Upstream
    {

        // the graph's validator is the upstream's own, which the proxy passes on: the upstream decides its revalidation
        @GET
        @Path("graph")
        public Response graph(@Context Request request)
        {
            EntityTag tag = new EntityTag("upstream-graph");
            Response.ResponseBuilder notModified = request.evaluatePreconditions(tag);
            if (notModified != null) return notModified.build();

            return Response.ok("<http://example.org/doc> a <http://example.org/Doc> .", "text/turtle").tag(tag).build();
        }

        @GET
        @Path("select")
        public Response select()
        {
            return Response.ok("<?xml version=\"1.0\"?><sparql xmlns=\"http://www.w3.org/2005/sparql-results#\"><head><variable name=\"s\"/></head>"
                + "<results><result><binding name=\"s\"><uri>http://example.org/doc</uri></binding></result></results></sparql>",
                "application/sparql-results+xml").tag("upstream-select").build();
        }

        @GET
        @Path("ask")
        public Response ask()
        {
            return Response.ok("<?xml version=\"1.0\"?><sparql xmlns=\"http://www.w3.org/2005/sparql-results#\"><head/><boolean>true</boolean></sparql>",
                "application/sparql-results+xml").tag("upstream-ask").build();
        }

    }

    @Override
    protected Application configure()
    {
        forceSet(TestProperties.CONTAINER_PORT, "0");
        return new ResourceConfig(Upstream.class);
    }

    @BeforeEach
    public void init()
    {
        Client upstreamClient = com.atomgraph.client.Application.getClient(new ClientConfig());
        // named apart from the filter's own fields, which an anonymous subclass would otherwise resolve to
        MediaTypes proxyMediaTypes = new MediaTypes();

        filter = new ProxyRequestFilter()
        {

            @Override
            public Client getClient()
            {
                return upstreamClient;
            }

            @Override
            public MediaTypes getMediaTypes()
            {
                return proxyMediaTypes;
            }

            // the request being proxied supplies the method, Accept and validators the response is negotiated against
            @Override
            public Request getRequest()
            {
                return current;
            }

            @Override
            public HttpHeaders getHttpHeaders()
            {
                return current;
            }

        };
    }

    protected Response proxy(String path, String ifNoneMatch)
    {
        current = new ContainerRequest(URI.create("http://localhost:8080/"), URI.create("http://localhost:8080/"),
            "GET", null, new MapPropertiesDelegate(), null);
        current.header(HttpHeaders.ACCEPT, "application/n-triples, application/sparql-results+xml");
        if (ifNoneMatch != null) current.header(HttpHeaders.IF_NONE_MATCH, ifNoneMatch);
        current.setEntityStream(new ByteArrayInputStream(new byte[0]));

        return filter.proxy(current, filter.getClient().target(getBaseUri().resolve(path)));
    }

    /**
     * Proxies the path once for the proxy's own ETag, then again with it as If-None-Match.
     *
     * @param path upstream path
     */
    protected void assertRevalidatesAsNotModified(String path)
    {
        Response first = proxy(path, null);
        assertEquals(Response.Status.OK.getStatusCode(), first.getStatus(), "the first request is answered in full");
        assertNotNull(first.getEntityTag(), "the proxy tags what it serves");
        String etag = first.getHeaderString(HttpHeaders.ETAG);

        Response revalidation = proxy(path, etag);
        // the bug: Core decides 304 against the proxy's ETag, then the upstream's 200 overwrites the status and the
        // client receives 200 OK with no body - a blank page in a browser
        assertFalse(revalidation.getStatus() == Response.Status.OK.getStatusCode() && !revalidation.hasEntity(),
            "a 200 without a body: status " + revalidation.getStatus());
        assertEquals(Response.Status.NOT_MODIFIED.getStatusCode(), revalidation.getStatus(), "a revalidation that still matches is 304 Not Modified");
    }

    @Test
    public void testGraphRevalidationIsNotModified()
    {
        assertRevalidatesAsNotModified("graph");
    }

    @Test
    public void testResultSetRevalidationIsNotModified()
    {
        assertRevalidatesAsNotModified("select");
    }

    @Test
    public void testBooleanRevalidationIsNotModified()
    {
        assertRevalidatesAsNotModified("ask");
    }

    @Test
    public void testStaleValidatorGetsTheBody()
    {
        Response response = proxy("graph", "\"stale\"");

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertNotNull(response.getEntity(), "a validator that does not match is answered in full");
    }

}
