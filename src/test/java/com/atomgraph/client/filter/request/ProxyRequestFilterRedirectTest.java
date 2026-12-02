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
import com.atomgraph.core.exception.BadGatewayException;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.ClientRequestFilter;
import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;
import org.glassfish.jersey.client.ClientProperties;
import org.glassfish.jersey.internal.MapPropertiesDelegate;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.glassfish.jersey.test.TestProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The proxy against a real upstream: redirects between http and https are followed by the proxy, not relayed to
 * the caller. The test server speaks plain HTTP only, so the proxy's client maps both schemes of the fictional
 * upstream host onto it - the proxy still sees, and has to follow, the scheme switch in each Location.
 *
 * @author Martynas Jusevičius {@literal <martynas@atomgraph.com>}
 */
public class ProxyRequestFilterRedirectTest extends JerseyTest
{

    private static final String UPSTREAM_HOST = "upstream.example";

    private final List<URI> requested = new ArrayList<>();
    private ProxyRequestFilter filter;

    /** The upstream: a document, a redirect to any URL, and a redirect that switches scheme forever */
    @Path("/")
    public static class Upstream
    {

        @GET
        @Path("doc")
        public Response doc()
        {
            return Response.ok("<> a <http://example.org/Doc> .", "text/turtle").build();
        }

        @GET
        @Path("hop")
        public Response hop(@QueryParam("to") String to)
        {
            return Response.status(Response.Status.FOUND).location(URI.create(to)).build();
        }

        @GET
        @Path("loop/{scheme}")
        public Response loop(@PathParam("scheme") String scheme)
        {
            String other = scheme.equals("http") ? "https" : "http";
            return Response.status(Response.Status.FOUND).location(URI.create(other + "://" + UPSTREAM_HOST + "/loop/" + other)).build();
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
        URI server = getBaseUri();
        // both schemes of the upstream host reach the plain HTTP test server; every request is recorded under its logical URI
        ClientRequestFilter rewrite = requestContext ->
        {
            URI uri = requestContext.getUri();
            requested.add(uri);
            if (UPSTREAM_HOST.equals(uri.getHost()))
                requestContext.setUri(UriBuilder.fromUri(uri).scheme(server.getScheme()).host(server.getHost()).port(server.getPort()).build());
        };
        // every request travels over HTTP here, so the connector would take each hop for a same-scheme redirect and follow it
        // itself, past the rewrite; it never follows one across schemes, which is all these hops are, so it follows none
        Client upstreamClient = ClientBuilder.newClient().register(rewrite).property(ClientProperties.FOLLOW_REDIRECTS, false);
        requested.clear();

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
                return new MediaTypes();
            }

            // which upstream answered, and with what - converting the body is not what is under test
            @Override
            protected Response getResponse(Response clientResponse, URI targetURI, String method)
            {
                return Response.status(clientResponse.getStatus()).header("X-Proxied-URI", targetURI).build();
            }

        };
    }

    protected ContainerRequest getRequest()
    {
        ContainerRequest request = new ContainerRequest(URI.create("http://localhost:8080/"), URI.create("http://localhost:8080/"),
            "GET", null, new MapPropertiesDelegate(), null);
        request.setEntityStream(new ByteArrayInputStream(new byte[0]));
        return request;
    }

    protected Response proxy(URI target)
    {
        return filter.proxy(getRequest(), filter.getClient().target(target));
    }

    @Test
    public void testHttpToHttpsRedirectIsFollowed()
    {
        // purl.org's shape: a 302 from http to https, which used to reach the browser
        Response response = proxy(URI.create("http://" + UPSTREAM_HOST + "/hop?to=https://" + UPSTREAM_HOST + "/doc"));

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertEquals("https://" + UPSTREAM_HOST + "/doc", response.getHeaderString("X-Proxied-URI"));
    }

    @Test
    public void testRedirectChainAcrossSchemesIsFollowed()
    {
        // http -> https -> http -> https document, each hop a 302 across schemes, as on the purl.org -> dublincore.org chain
        URI last = URI.create("http://" + UPSTREAM_HOST + "/hop?to=https://" + UPSTREAM_HOST + "/doc");
        URI middle = UriBuilder.fromUri("https://" + UPSTREAM_HOST + "/hop").queryParam("to", last.toString()).build();
        URI first = UriBuilder.fromUri("http://" + UPSTREAM_HOST + "/hop").queryParam("to", middle.toString()).build();
        Response response = proxy(first);

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertEquals("https://" + UPSTREAM_HOST + "/doc", response.getHeaderString("X-Proxied-URI"));
        assertEquals(4, requested.size(), "one request per hop and one for the document: " + requested);
    }

    @Test
    public void testRedirectLoopStopsAtTheLimit()
    {
        assertThrows(BadGatewayException.class, () -> proxy(URI.create("http://" + UPSTREAM_HOST + "/loop/http")));
        // the first request and MAX_REDIRECTS followed ones
        assertEquals(ProxyRequestFilter.MAX_REDIRECTS + 1, requested.size(), "requests made before giving up: " + requested);
    }

}
