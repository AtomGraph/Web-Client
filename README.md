AtomGraph Web-Client is a Linked Data web client. If you have a triplestore with RDF data that you want to publish
and/or build an end-user application on it, or would like to explore Linked Open Data, Web-Client provides the components you need.

Web-Client renders (X)HTML user interface by transforming ["plain" RDF/XML](https://jena.apache.org/documentation/io/rdf-output.html#rdfxml) (without nested resource descriptions)
using [XSLT 3.0](https://www.w3.org/TR/xslt30/) stylesheets.

![AtomGraph Web-Client showing the DBpedia description of Tim Berners-Lee](screenshot.png)

Features
========

What AWC provides for users as out-of-the-box generic features:
* loading RDF data from remote Linked Data sources
* multilingual, responsive user interface built on the [LinkedDataHub design system](https://github.com/AtomGraph/LinkedDataHub) — vendored design tokens and `ac-*` component primitives, no CSS framework
* multiple RDF rendering modes (currently item/list/table/map/graph/grid)
* RDF editing mode based on [RDF/POST](https://atomgraph.github.io/RDF-POST/) encoding
* SPARQL query editor ([YASQE](https://github.com/zazuko/Yasgui) 4) with interactive results

Getting started
===============

* [what is Linked Data](https://github.com/AtomGraph/Web-Client/wiki/What-is-Linked-Data)
* [installing Web-Client](https://github.com/AtomGraph/Web-Client/wiki/Installation)
* [extending Web-Client](https://github.com/AtomGraph/Web-Client/wiki/Extending-Web-Client)

For full documentation, see the [wiki index](https://github.com/AtomGraph/Web-Client/wiki).

Usage
=====

Docker
------

Web-Client is available from Docker Hub as [`atomgraph/web-client`](https://hub.docker.com/r/atomgraph/web-client/) image.
It accepts the following environment variables (that become webapp context parameters):

<dl>
    <dt><code>STYLESHEET</code></dt>
    <dd>Custom XSLT stylesheet</dd>
    <dd>URI, optional</dd>
    <dt><code>RESOLVING_UNCACHED</code></dt>
    <dd>If <code>true</code>, the stylesheet will attempt to resolve (dereference) URI resources in the rendered RDF data to improve the UX</dd>
    <dd><code>true</code>/<code>false</code>, optional</dd>
</dl>

Run Web-Client with the [default XSLT stylesheet](https://github.com/AtomGraph/Web-Client/blob/master/src/main/webapp/static/com/atomgraph/client/xsl/layout.xsl) like this:

    docker run -p 8080:8080 atomgraph/web-client

Web-Client will be available on [http://localhost:8080](http://localhost:8080). Enter the URI of a Linked Data resource in the address bar,
or pass it as the `uri` parameter: [http://localhost:8080/?uri=http%3A%2F%2Fdbpedia.org%2Fresource%2FTim_Berners-Lee](http://localhost:8080/?uri=http%3A%2F%2Fdbpedia.org%2Fresource%2FTim_Berners-Lee)
opens the page in the screenshot above.

Maven
-----

Web-Client is released on Maven Central as [`com.atomgraph:client`](https://central.sonatype.com/artifact/com.atomgraph/client).

Building
--------

Building requires Java 21 and Maven. Build the webapp (WAR) like this:

    mvn clean install

or the Docker image like this:

    docker build -t atomgraph/web-client .

Support
=======

Please [report issues](https://github.com/AtomGraph/Web-Client/issues) if you've encountered a bug or have a feature request.

Commercial AtomGraph consulting, development, and support are available from [AtomGraph](https://atomgraph.com).

Community
=========

Please join the W3C [Declarative Linked Data Apps Community Group](https://www.w3.org/community/declarative-apps/) to discuss
and develop AtomGraph and declarative Linked Data architecture in general.
