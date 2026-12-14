package io.github.ninadgawad.xmlconsumer.label;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.w3c.dom.Node;

/**
 * Reads one HL7 version 3 structured product label.
 *
 * <p>A label is a modest, deeply nested document where most values sit in attributes and the wanted
 * pieces are far apart. That is where loading a DOM and querying it with XPath pays off.
 */
public final class LabelParser implements FeedParser<Label> {

  private static final String PRODUCTS = "//v3:section/v3:subject/v3:manufacturedProduct";
  private static final String ORGANIZATION =
      "/v3:document/v3:author/v3:assignedEntity/v3:representedOrganization/v3:name";

  @Override
  public void parse(InputStream in, Consumer<? super Label> sink) {
    var document = Dom.read(in);
    var dom = new Dom();
    var roots = dom.nodes(document, "/v3:document");
    if (roots.isEmpty()) {
      throw new FeedParseException("Not a medicine label: the root element is not an HL7 document");
    }
    Node root = roots.getFirst();

    var products = new ArrayList<Product>();
    for (Node outer : dom.nodes(document, PRODUCTS)) {
      // Older labels call the inner element manufacturedMedicine.
      var inner = dom.nodes(outer, "v3:manufacturedProduct | v3:manufacturedMedicine");
      for (Node product : inner) {
        List<String> routes =
            dom
                .nodes(outer, "v3:consumedIn/v3:substanceAdministration/v3:routeCode/@displayName")
                .stream()
                .map(Node::getNodeValue)
                .toList();
        products.add(product(dom, product, routes));
        for (Node part : dom.nodes(product, "v3:part/v3:partProduct")) {
          products.add(product(dom, part, routes));
        }
      }
    }

    sink.accept(
        new Label(
            dom.text(root, "v3:setId/@root"),
            version(dom.text(root, "v3:versionNumber/@value")),
            date(dom.text(root, "v3:effectiveTime/@value")),
            dom.text(root, "v3:code/@displayName"),
            dom.nodes(root, "v3:title").stream().map(LabelParser::prose).findFirst().orElse(""),
            dom.text(document, ORGANIZATION),
            products));
  }

  /** Title text, in which a {@code <br/>} separates words. */
  private static String prose(Node title) {
    var text = new StringBuilder();
    append(title, text);
    return text.toString().strip().replaceAll("\\s+", " ");
  }

  private static void append(Node node, StringBuilder text) {
    switch (node.getNodeType()) {
      case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> text.append(node.getNodeValue());
      case Node.ELEMENT_NODE -> {
        if ("br".equals(node.getLocalName())) {
          text.append(' ');
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
          append(child, text);
        }
      }
      default -> {}
    }
  }

  private static Product product(Dom dom, Node node, List<String> routes) {
    return new Product(
        dom.text(node, "v3:name"),
        optional(dom.text(node, "v3:asEntityWithGeneric/v3:genericMedicine/v3:name")),
        dom.text(node, "v3:code/@code"),
        dom.text(node, "v3:formCode/@displayName"),
        routes,
        dom.nodes(node, "v3:ingredient").stream().map(i -> ingredient(dom, i)).toList());
  }

  private static Ingredient ingredient(Dom dom, Node node) {
    return new Ingredient(
        dom.text(node, "v3:ingredientSubstance/v3:name"),
        optional(dom.text(node, "v3:ingredientSubstance/v3:code/@code")),
        Ingredient.Role.fromClassCode(dom.text(node, "@classCode")),
        strength(dom, node));
  }

  private static Optional<Ingredient.Strength> strength(Dom dom, Node node) {
    String amount = dom.text(node, "v3:quantity/v3:numerator/@value");
    String per = dom.text(node, "v3:quantity/v3:denominator/@value");
    if (amount.isEmpty() || per.isEmpty()) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          new Ingredient.Strength(
              new BigDecimal(amount),
              dom.text(node, "v3:quantity/v3:numerator/@unit"),
              new BigDecimal(per),
              dom.text(node, "v3:quantity/v3:denominator/@unit")));
    } catch (NumberFormatException e) {
      throw new FeedParseException("Ingredient quantity is not a number: " + amount, e);
    }
  }

  private static int version(String value) {
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException e) {
      throw new FeedParseException("Label has no usable version number: '" + value + "'", e);
    }
  }

  private static Optional<LocalDate> date(String value) {
    try {
      return optional(value).map(v -> LocalDate.parse(v, DateTimeFormatter.BASIC_ISO_DATE));
    } catch (DateTimeParseException e) {
      throw new FeedParseException("Label has an invalid effective date: " + value, e);
    }
  }

  private static Optional<String> optional(String value) {
    return value.isEmpty() ? Optional.empty() : Optional.of(value);
  }
}
