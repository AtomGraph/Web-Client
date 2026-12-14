<?xml version="1.0" encoding="UTF-8"?>
<!--
Copyright 2012 Martynas Jusevičius <martynas@atomgraph.com>

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->
<!--
Groups and sorts the triples of plain RDF/XML, to ease further XSLT processing: one element per subject, which merges
the properties of every rdf:Description of it, the subjects with a URI first, sorted by it, then the blank nodes, sorted
by node ID; a subject's properties, from all its descriptions together, sorted by name, then by object. A description
with no property is left out, as is one that names its subject neither by rdf:about nor by rdf:nodeID. Every sort is by
Unicode codepoint, so Saxon-HE and Saxon-JS order alike.

The input is the RDF/XML Jena's plain writer gives: subjects as children of rdf:RDF, properties as their children.
Nested descriptions are not taken apart.
-->
<xsl:stylesheet version="3.0"
xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
xmlns:xs="http://www.w3.org/2001/XMLSchema"
xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
xmlns:ac="https://w3id.org/atomgraph/client#"
exclude-result-prefixes="#all">

    <xsl:output indent="yes" method="xml" encoding="UTF-8" media-type="application/rdf+xml"/>
    <xsl:strip-space elements="*"/>

    <xsl:mode name="ac:GroupTriples" on-no-match="text-only-copy"/>

    <xsl:template match="document-node()" mode="ac:GroupTriples">
        <xsl:copy>
            <xsl:apply-templates mode="#current"/>
        </xsl:copy>
    </xsl:template>

    <!-- rdf:RDF's own attributes are not copied: an xml:base would change base-uri() under it, which the stylesheets read as
         the document's URI -->
    <xsl:template match="rdf:RDF" mode="ac:GroupTriples">
        <xsl:copy>
            <!-- URI resources -->
            <xsl:for-each-group select="*[*][@rdf:about]" group-by="@rdf:about">
                <xsl:sort select="current-grouping-key()" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>

                <xsl:apply-templates select="." mode="#current">
                    <xsl:with-param name="descriptions" select="current-group()"/>
                </xsl:apply-templates>
            </xsl:for-each-group>

            <!-- blank nodes -->
            <xsl:for-each-group select="*[*][@rdf:nodeID]" group-by="@rdf:nodeID">
                <xsl:sort select="current-grouping-key()" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>

                <xsl:apply-templates select="." mode="#current">
                    <xsl:with-param name="descriptions" select="current-group()"/>
                </xsl:apply-templates>
            </xsl:for-each-group>
        </xsl:copy>
    </xsl:template>

    <!-- a subject: the first of its descriptions, with the properties of all of them -->
    <xsl:template match="rdf:RDF/*[@rdf:about] | rdf:RDF/*[@rdf:nodeID]" mode="ac:GroupTriples">
        <xsl:param name="descriptions" select="." as="element()+"/>

        <xsl:copy>
            <xsl:copy-of select="@*"/>

            <xsl:apply-templates select="$descriptions/*" mode="#current">
                <xsl:sort select="namespace-uri() || local-name()" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
                <xsl:sort select="@rdf:resource" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
                <xsl:sort select="@rdf:nodeID" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
                <xsl:sort select="@rdf:datatype" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
                <xsl:sort select="@xml:lang" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
                <xsl:sort select="string()" collation="http://www.w3.org/2005/xpath-functions/collation/codepoint"/>
            </xsl:apply-templates>
        </xsl:copy>
    </xsl:template>

    <!-- a property, with its object -->
    <xsl:template match="rdf:RDF/*/*" mode="ac:GroupTriples">
        <xsl:copy-of select="."/>
    </xsl:template>

</xsl:stylesheet>
