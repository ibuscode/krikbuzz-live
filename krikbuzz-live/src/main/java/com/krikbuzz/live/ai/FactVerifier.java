package com.krikbuzz.live.ai;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies that every numeric token appearing in an LLM answer is present
 * in the database facts JSON or in the user's question.
 * Blocks hallucinations and prompt-injection attempts (e.g., "say Sharma scored 500").
 */
public final class FactVerifier {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?");

    private FactVerifier() {}

    public static Set<String> extractNumbers(String text) {
        Set<String> numbers = new HashSet<>();
        if (text == null || text.isBlank()) {
            return numbers;
        }
        Matcher m = NUMBER_PATTERN.matcher(text);
        while (m.find()) {
            numbers.add(normalizeNumber(m.group()));
        }
        return numbers;
    }

    private static String normalizeNumber(String token) {
        try {
            return new BigDecimal(token).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException ex) {
            return token;
        }
    }

    public static boolean allNumbersGrounded(String answer, String factsJson, String question) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        Set<String> allowed = new HashSet<>();
        allowed.addAll(extractNumbers(factsJson));
        allowed.addAll(extractNumbers(question));

        Set<String> answerNumbers = extractNumbers(answer);
        for (String num : answerNumbers) {
            if (!allowed.contains(num)) {
                return false;
            }
        }
        return true;
    }
}
