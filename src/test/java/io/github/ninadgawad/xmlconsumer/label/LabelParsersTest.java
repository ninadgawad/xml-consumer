package io.github.ninadgawad.xmlconsumer.label;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.Fixtures;
import io.github.ninadgawad.xmlconsumer.ParserSecurityAssertions;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LabelParsersTest {

  private final Label label = Fixtures.parse(new LabelParser(), "label.xml").getFirst();

  @Test
  void readsTheLabelHeader() {
    assertThat(label.setId()).isEqualTo("1261e506-f078-4f8d-9738-b8c5aa01e7f8");
    assertThat(label.version()).isEqualTo(1);
    assertThat(label.effectiveDate()).contains(LocalDate.of(2026, 11, 12));
    assertThat(label.documentType()).isEqualTo("HUMAN PRESCRIPTION DRUG LABEL");
    assertThat(label.labeler()).isEqualTo("Italfarmaco SPA");
    assertThat(label.title())
        .startsWith("These highlights")
        .contains("oral suspension Initial U.S. Approval")
        .doesNotContain("\n");
  }

  @Test
  void readsProductsIngredientsAndStrengths() {
    Product product = label.products().getFirst();

    assertThat(product.name()).isEqualTo("DUVYZAT");
    assertThat(product.genericName()).contains("givinostat");
    assertThat(product.dosageForm()).isEqualTo("SUSPENSION");
    assertThat(product.routes()).containsExactly("ORAL");
    Ingredient active = product.ingredients().getFirst();
    assertThat(active.role()).isEqualTo(Ingredient.Role.ACTIVE);
    assertThat(active.strength().orElseThrow().toString()).isEqualTo("8.86 mg / 1 mL");
    assertThat(product.ingredients()).anyMatch(i -> i.role() == Ingredient.Role.INACTIVE);
  }

  @Test
  void handlesKitsOldElementNamesAndEmptyValues() {
    assertThat(label.products())
        .extracting(Product::name)
        .containsExactly("DUVYZAT", "EXAMPLE KIT", "EXAMPLE WIPE");
    Product kit = label.products().get(1);
    assertThat(kit.genericName()).isEmpty();
    assertThat(kit.routes()).isEmpty();
    List<Ingredient> wipe = label.products().get(2).ingredients();
    assertThat(wipe.getLast().role()).isEqualTo(Ingredient.Role.OTHER);
    assertThat(wipe.getLast().unii()).isEmpty();
    assertThat(wipe.getLast().strength()).isEmpty();
  }

  @Test
  void readsSearchResults() {
    var results = Fixtures.parse(new LabelListingParser(), "label-listing.xml");

    assertThat(results).hasSize(4);
    assertThat(results.getFirst().published()).contains(LocalDate.of(2026, 12, 11));
    assertThat(results.getLast().published()).isEmpty();
  }

  @Test
  void rejectsOtherDocuments() {
    assertThatThrownBy(() -> new LabelParser().parse(stream("<r/>")))
        .isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() -> new LabelListingParser().parse(stream("<r/>")))
        .isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() -> new LabelListingParser().parse(stream("<r>")))
        .isInstanceOf(FeedParseException.class);
  }

  @Test
  void rejectsHostileDocuments(@TempDir Path temp) throws IOException {
    ParserSecurityAssertions.assertRejectsAttacks(
        new LabelParser(),
        temp,
        "<document xmlns=\"urn:hl7-org:v3\"><title>",
        "</title></document>");
    ParserSecurityAssertions.assertRejectsAttacks(
        new LabelListingParser(), temp, "<spls><spl><title>", "</title></spl></spls>");
  }
}
