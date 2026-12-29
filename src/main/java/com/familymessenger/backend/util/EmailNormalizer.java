package com.familymessenger.backend.util;

import java.util.Locale;

/**
 * Единый вид почты для хранения и поиска: без пробелов по краям, строчными буквами
 * One form of an email for storage and lookup: no surrounding spaces, lowercase
 */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
