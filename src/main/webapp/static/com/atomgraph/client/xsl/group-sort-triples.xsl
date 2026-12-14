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
Groups the triples of RDF/XML by subject, as Jena's plain writer does: one element per subject, the first that describes
it, with the properties of every element that does. Subjects and properties keep the order they first appear in; nothing
is sorted, which the stylesheets that render the result do themselves, by label. A subject element with no property is
left out, as is one that names its subject neither by rdf:about nor by rdf:nodeID.

The input is RDF/XML with subjects as children of rdf:RDF and properties as their children: Jena's plain RDF/XML, or
one rdf:Description per triple. Nested descriptions are not taken apart.

ac:group-triples() does the grouping, and the ac:GroupTriples mode applies it to a document. The module declares no
xsl:output and no xsl:strip-space, which would apply to the whole of any stylesheet that imports or includes it:
common.xsl declares those for the Web-Client layer.
-->
<xsl:stylesheet version="3.0"
xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
xmlns:xs="http://www.w3.org/2001/XMLSchema"
xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
xmlns:ac="https://w3id.org/atomgraph/client#"
exclude-result-prefixes="#all">

    <xsl:function name="ac:group-triples" as="element(rdf:RDF)">
        <xsl:param name="rdf" as="element(rdf:RDF)"/>

        <!-- rdf:RDF with its namespaces, not its attributes: an xml:base would change base-uri() under it, which
             stylesheets read as the document's URI -->
        <xsl:copy select="$rdf">
            <xsl:for-each-group select="$rdf/*[*][@rdf:about or @rdf:nodeID]" group-by="if (@rdf:about) then 'about ' || @rdf:about else 'nodeID ' || @rdf:nodeID">
                <xsl:copy select="current-group()[1]">
                    <xsl:copy-of select="@*, current-group()/*"/>
                </xsl:copy>
            </xsl:for-each-group>
        </xsl:copy>
    </xsl:function>

    <xsl:mode name="ac:GroupTriples" on-no-match="text-only-copy"/>

    <xsl:template match="document-node()" mode="ac:GroupTriples">
        <xsl:copy>
            <xsl:apply-templates mode="#current"/>
        </xsl:copy>
    </xsl:template>

    <xsl:template match="rdf:RDF" mode="ac:GroupTriples">
        <xsl:sequence select="ac:group-triples(.)"/>
    </xsl:template>

</xsl:stylesheet>
