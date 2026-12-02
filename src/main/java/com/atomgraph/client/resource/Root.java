/**
 *  Copyright 2025 Martynas Jusevičius <martynas@atomgraph.com>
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
package com.atomgraph.client.resource;

import com.atomgraph.client.vocabulary.AC;
import java.net.URI;
import java.util.List;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;
import jakarta.ws.rs.core.UriInfo;
import org.apache.jena.rdf.model.ModelFactory;
import org.glassfish.jersey.uri.UriComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The application root. Proxy requests ({@code ?uri=}) never reach it - the
 * {@link com.atomgraph.client.filter.request.ProxyRequestFilter} aborts them pre-matching - so it
 * only handles the non-proxy cases: turning a SPARQL Protocol {@code ?endpoint=}/{@code ?query=} pair into a
 * redirect to the proxied query URL, the query editor for a {@code ?query=} without an endpoint, and 404 when
 * no resource URI is supplied. A query in the URL is what the stylesheet renders the editor for.
 *
 * @author Martynas Jusevičius {@literal <martynas@atomgraph.com>}
 */
@Path("/")
public class Root
{

    private static final Logger log = LoggerFactory.getLogger(Root.class);

    /**
     * Handles non-proxy GET requests.
     *
     * @param endpoint SPARQL endpoint URI
     * @param query SPARQL query string
     * @param modes layout modes
     * @param uriInfo URI information
     * @return redirect to the proxied SPARQL Protocol URL, or the query editor
     */
    @GET
    public Response get(@QueryParam("endpoint") URI endpoint, @QueryParam("query") String query, @QueryParam("mode") List<URI> modes, @Context UriInfo uriInfo)
    {
        // if SPARQL endpoint and query are provided, build a SPARQL Protocol URI and then redirect to a URI that proxies it
        if (endpoint != null && query != null)
        {
            if (log.isDebugEnabled()) log.debug("Redirecting from endpoint/query URL to a proxied URL");
            String encodedQuery = UriComponent.encode(query, UriComponent.Type.UNRESERVED); // manually encode query string because UriBuilder::build will complain about {}
            URI sparqlUrl = UriBuilder.fromUri(endpoint).queryParam(AC.query.getLocalName(), encodedQuery).build();
            String encodedSparqlUrl = UriComponent.encode(sparqlUrl.toString(), UriComponent.Type.UNRESERVED); // manually encode URL
            UriBuilder builder = uriInfo.getBaseUriBuilder().queryParam(AC.uri.getLocalName(), encodedSparqlUrl);
            // the proxied page keeps the endpoint and query, which the editor shows above the results, and the request's display modes
            builder.queryParam(AC.endpoint.getLocalName(), UriComponent.encode(endpoint.toString(), UriComponent.Type.UNRESERVED));
            builder.queryParam(AC.query.getLocalName(), encodedQuery);
            if (modes != null) modes.forEach(mode -> builder.queryParam(AC.mode.getLocalName(), UriComponent.encode(mode.toString(), UriComponent.Type.UNRESERVED)));
            URI uri = builder.build();

            return Response.seeOther(uri).build();
        }

        // a query with no endpoint yet: the editor, with nothing to run it against
        if (query != null) return Response.ok(ModelFactory.createDefaultModel()).build();

        throw new NotFoundException("Resource URI not supplied");
    }

}
