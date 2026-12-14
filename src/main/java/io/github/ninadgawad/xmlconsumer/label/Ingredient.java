package io.github.ninadgawad.xmlconsumer.label;

import java.math.BigDecimal;
import java.util.Optional;

/** One substance in a product. {@code unii} is the FDA's Unique Ingredient Identifier. */
public record Ingredient(
    String name, Optional<String> unii, Role role, Optional<Strength> strength) {

  /** What the substance is there for. */
  public enum Role {
    ACTIVE,
    INACTIVE,
    OTHER;

    /** Maps an HL7 ingredient class code, such as {@code ACTIB} or {@code IACT}. */
    static Role fromClassCode(String classCode) {
      return switch (classCode) {
        case String code when code.startsWith("ACTI") -> ACTIVE;
        case "IACT" -> INACTIVE;
        default -> OTHER;
      };
    }
  }

  /** An amount per amount, for example 8.86 mg per 1 mL. */
  public record Strength(BigDecimal amount, String unit, BigDecimal per, String perUnit) {

    @Override
    public String toString() {
      return "%s %s / %s %s".formatted(amount.toPlainString(), unit, per.toPlainString(), perUnit);
    }
  }
}
