package com.anvorax.common.util;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared text handling for user-authored content: hashtags, mentions and
 * excerpts. Kept in one place so a post, a comment and a video description all
 * tokenize identically — search and trending depend on that consistency.
 */
public final class TextParser {

	private static final Pattern HASHTAG = Pattern.compile("#([\\p{L}0-9_]{1,50})");
	private static final Pattern MENTION = Pattern.compile("@([A-Za-z0-9_.]{3,30})");
	private static final Pattern WHITESPACE = Pattern.compile("\\s+");

	/** Words too common to be worth indexing or ranking on. */
	private static final Set<String> STOP_WORDS = Set.of(
			"the", "and", "for", "you", "your", "with", "this", "that", "from", "have", "has", "was", "are",
			"but", "not", "all", "can", "will", "just", "out", "get", "how", "why", "what", "when", "who");

	private TextParser() {
	}

	/** Lower-cased, de-duplicated, order-preserving hashtags. */
	public static List<String> hashtags(String text) {
		return matchAll(HASHTAG, text);
	}

	/** Lower-cased, de-duplicated usernames referenced with {@code @}. */
	public static List<String> mentions(String text) {
		return matchAll(MENTION, text);
	}

	/** Content words for search indexing and keyword overlap scoring. */
	public static List<String> keywords(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		Set<String> keywords = new LinkedHashSet<>();
		for (String token : WHITESPACE.split(text.toLowerCase(Locale.ROOT))) {
			String cleaned = token.replaceAll("[^\\p{L}0-9]", "");
			if (cleaned.length() >= 3 && !STOP_WORDS.contains(cleaned)) {
				keywords.add(cleaned);
			}
		}
		return List.copyOf(keywords);
	}

	/**
	 * Folds a caller-supplied tag into the exact form {@link #hashtags} stores, so
	 * {@code /hashtag/AnvoraX}, {@code /hashtag/#anvorax} and {@code /hashtag/anvorax}
	 * all hit the same index entry.
	 */
	public static String normalizeTag(String tag) {
		if (tag == null) {
			return "";
		}
		return tag.trim().replace("#", "").toLowerCase(Locale.ROOT);
	}

	public static String excerpt(String text, int maxLength) {
		if (text == null) {
			return null;
		}
		String collapsed = WHITESPACE.matcher(text.trim()).replaceAll(" ");
		if (collapsed.length() <= maxLength) {
			return collapsed;
		}
		return collapsed.substring(0, Math.max(maxLength - 1, 0)).trim() + "…";
	}

	/** Escapes a user string so it can be used safely inside a regex query. */
	public static String literal(String value) {
		return Pattern.quote(value == null ? "" : value);
	}

	private static List<String> matchAll(Pattern pattern, String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		Set<String> found = new LinkedHashSet<>();
		Matcher matcher = pattern.matcher(text);
		while (matcher.find()) {
			found.add(matcher.group(1).toLowerCase(Locale.ROOT));
		}
		return List.copyOf(found);
	}
}
