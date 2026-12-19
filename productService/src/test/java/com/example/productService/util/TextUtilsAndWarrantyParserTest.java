package com.example.productService.util;

import com.example.productService.entity.Product;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextUtilsAndWarrantyParserTest {

    private static boolean matches(String keyword, String text) {
        Pattern pattern = Pattern.compile(".*" + TextUtils.toAccentInsensitiveRegex(keyword) + ".*",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return pattern.matcher(text).matches();
    }

    @Test
    void keywordRegexIgnoresCaseAndAccents() {
        assertTrue(matches("dien thoai", "\u0110i\u1ec7n Tho\u1ea1i Samsung"));
        assertTrue(matches("\u0110I\u1ec6N", "dien thoai"));
        assertTrue(matches("IPHONE", "iPhone 17 Pro"));
        assertFalse(matches("ipad", "iPhone 17 Pro"));
    }

    @Test
    void keywordRegexEscapesSpecialCharacters() {
        assertTrue(matches("a+b(", "x a+b( y"));
        assertFalse(matches(".*", "abc"));
    }

    private static Product.ProductAttribute attribute(String name, String value) {
        return Product.ProductAttribute.builder().name(name).value(value).build();
    }

    @Test
    void warrantyIsParsedFromAttributeNameAndValue() {
        assertEquals(12, WarrantyParser.monthsOrDefault(List.of(attribute("Th\u1eddi gian b\u1ea3o h\u00e0nh", "1 n\u0103m"))));
        assertEquals(24, WarrantyParser.monthsOrDefault(List.of(attribute("Warranty", "24 months"))));
        assertEquals(18, WarrantyParser.monthsOrDefault(List.of(attribute("B\u1ea3o h\u00e0nh", "18 th\u00e1ng"))));
        assertEquals(24, WarrantyParser.monthsOrDefault(List.of(attribute("Bao hanh", "2 years"))));
    }

    @Test
    void warrantyFallsBackToDefault() {
        assertEquals(12, WarrantyParser.monthsOrDefault(null));
        assertEquals(12, WarrantyParser.monthsOrDefault(List.of(attribute("Chipset", "A19 Pro"))));
        assertEquals(Optional.empty(), WarrantyParser.parseMonths("no numbers"));
        assertEquals(12, WarrantyParser.monthsOrDefault(List.of(attribute("Warranty", "unknown"))));
    }
}
