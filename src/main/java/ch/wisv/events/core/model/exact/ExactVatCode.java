package ch.wisv.events.core.model.exact;

import ch.wisv.events.core.util.VatRate;
import java.util.Locale;
import java.util.Optional;
import lombok.Getter;

/**
 * Btw-code as the Exact import expects it. Exact books the amounts as VAT inclusive, hence the "I".
 */
@Getter
public enum ExactVatCode {

    /** Exempt from VAT (vrijgesteld). */
    EXEMPT("G", "Exempt (G)"),

    /** 9% VAT, included in the amount. */
    LOW("9I", "9% incl. (9I)"),

    /** 21% VAT, included in the amount. */
    HIGH("21I", "21% incl. (21I)");

    /** Code written to the Exact file. */
    private final String code;

    /** Label shown in the admin panel. */
    private final String label;

    ExactVatCode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * Parse a Btw-code. Accepts "G", "9I" and "21I" in any case, "9" and "21" for the inclusive codes, and the enum
     * names.
     *
     * @param raw code as typed or stored
     *
     * @return the code, or empty when it is blank or unknown
     */
    public static Optional<ExactVatCode> fromCode(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (code.equals("9") || code.equals("21")) {
            code += "I";
        }
        for (ExactVatCode value : values()) {
            if (value.code.equals(code) || value.name().equals(code)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    /**
     * The Btw-code matching a VAT rate that someone deliberately set on a product. VAT_FREE is the default every
     * product gets, so it says nothing and gives no code.
     *
     * @param vatRate VAT rate of the product
     *
     * @return the code, or empty for VAT_FREE or null
     */
    public static Optional<ExactVatCode> fromChosenVatRate(VatRate vatRate) {
        if (vatRate == null) {
            return Optional.empty();
        }
        return switch (vatRate) {
            case VAT_ZERO -> Optional.of(EXEMPT);
            case VAT_LOW -> Optional.of(LOW);
            case VAT_HIGH -> Optional.of(HIGH);
            case VAT_FREE -> Optional.empty();
        };
    }
}
