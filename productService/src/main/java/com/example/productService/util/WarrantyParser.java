package com.example.productService.util;

import com.example.productService.entity.Product;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the warranty period (in months) from the stored product attributes.
 */
public final class WarrantyParser {

    public static final int DEFAULT_WARRANTY_MONTHS = 12;

    private static final Pattern AMOUNT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(nam|year|yr|thang|month)?");

    private WarrantyParser() {
    }

    /** Warranty months of the product, or {@link #DEFAULT_WARRANTY_MONTHS} when no warranty attribute is stored. */
    public static int monthsOrDefault(List<Product.ProductAttribute> attributes) {
        return fromAttributes(attributes).orElse(DEFAULT_WARRANTY_MONTHS);
    }

    public static Optional<Integer> fromAttributes(List<Product.ProductAttribute> attributes) {
        if (attributes == null) {
            return Optional.empty();
        }
        for (Product.ProductAttribute attribute : attributes) {
            if (attribute == null || attribute.getName() == null || attribute.getValue() == null) {
                continue;
            }
            String name = TextUtils.stripAccents(attribute.getName());
            if (name.contains("bao hanh") || name.contains("warranty")) {
                Optional<Integer> months = parseMonths(attribute.getValue());
                if (months.isPresent()) {
                    return months;
                }
            }
        }
        return Optional.empty();
    }

    /** Parses values such as "12 months", "24 thang", "1 nam" (= 12) or a bare number (months). */
    public static Optional<Integer> parseMonths(String value) {
        if (value == null) {
            return Optional.empty();
        }
        Matcher matcher = AMOUNT.matcher(TextUtils.stripAccents(value));
        if (!matcher.find()) {
            return Optional.empty();
        }
        double amount = Double.parseDouble(matcher.group(1).replace(',', '.'));
        String unit = matcher.group(2);
        boolean years = unit != null && (unit.equals("nam") || unit.equals("year") || unit.equals("yr"));
        int months = (int) Math.round(years ? amount * 12 : amount);
        return months > 0 ? Optional.of(months) : Optional.empty();
    }
}
