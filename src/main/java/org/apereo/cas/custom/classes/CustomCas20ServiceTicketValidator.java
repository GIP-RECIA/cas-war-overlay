package org.apereo.cas.custom.classes;

import lombok.extern.slf4j.Slf4j;
import org.apereo.cas.client.validation.Cas20ServiceTicketValidator;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
public class CustomCas20ServiceTicketValidator extends Cas20ServiceTicketValidator {

    private static final Set<String> IGNORED_ELEMENTS = Set.of("user", "proxyGrantingTicket", "proxies");

    public CustomCas20ServiceTicketValidator(String casServerUrlPrefix) {
        super(casServerUrlPrefix);
    }

    @Override
    protected Map<String, Object> extractCustomAttributes(String xml) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            var builder = factory.newDocumentBuilder();
            var document = builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

            NodeList successNodes = document.getElementsByTagNameNS("*", "authenticationSuccess");
            if (successNodes.getLength() == 0) {
                return result;
            }

            Element success = (Element) successNodes.item(0);
            NodeList children = success.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if (node.getNodeType() != Node.ELEMENT_NODE) {
                    continue;
                }
                Element element = (Element) node;
                String name = element.getLocalName();
                if ("attributes".equals(name)) {
                    extractChildren(element, result);
                } else if (!IGNORED_ELEMENTS.contains(name)) {
                    addAttribute(result, name, element.getTextContent());
                }
            }

        } catch (Exception e) {
            throw new IllegalStateException("Unable to extract CAS attributes from validation response", e);
        }

        LOGGER.debug("Extracted attributes are : [{}]", result);
        return result;
    }

    private void extractChildren(Element parent, Map<String, Object> attributes) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                Element element = (Element) node;
                addAttribute(attributes, element.getLocalName(), element.getTextContent());
            }
        }
    }

    private void addAttribute(Map<String, Object> attributes, String name, String rawValue) {
        final Object value = normalizeValue(rawValue);
        final Object existing = attributes.get(name);
        if (existing == null) {
            attributes.put(name, value);
            return;
        }
        List<Object> values = new ArrayList<>();
        if (existing instanceof List<?> list) {
            values.addAll(list);
        } else {
            values.add(existing);
        }
        if (value instanceof List<?> list) {
            values.addAll(list);
        } else {
            values.add(value);
        }
        attributes.put(name, values);
    }

    private Object normalizeValue(String rawValue) {
        if (rawValue == null) {
            return null;
        }
        final String value = rawValue.trim();
        if (value.startsWith("[") && value.endsWith("]")) {
            final String content = value.substring(1, value.length() - 1).trim();
            if (content.isEmpty()) {
                return List.of();
            }
            return Arrays.stream(content.split(","))
                    .map(String::trim)
                    .map(item -> item.replaceAll("^\"|\"$", ""))
                    .toList();
        }
        return value;
    }

}