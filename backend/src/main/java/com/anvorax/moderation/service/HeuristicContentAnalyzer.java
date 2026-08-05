package com.anvorax.moderation.service;

import com.anvorax.moderation.model.ModerationAction;
import com.anvorax.moderation.model.ModerationVerdict;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A rule-based first line of defence.
 *
 * <p>No model credentials are available in this environment, so rather than a
 * stub that always returns {@code ALLOW} this implements the signals a real
 * pipeline would combine anyway — slur matching, shouting, link spam, repetition
 * and contact-details harvesting. Each contributes to a single score, and the
 * score maps to an action. When a real classifier is wired in, these stay useful
 * as cheap pre-filters that never need a network call.
 *
 * <p>Deliberately conservative on {@code BLOCK}: false positives on a social
 * platform are more damaging than a flagged item sitting in a review queue.
 */
@Service
public class HeuristicContentAnalyzer implements ContentAnalyzer {

	private static final double BLOCK_THRESHOLD = 0.85;
	private static final double FLAG_THRESHOLD = 0.45;

	/** Word-boundary matched so "assist" does not trip "ass". */
	private static final Pattern SEVERE = Pattern.compile(
			"\\b(kill yourself|kys|die in a fire|rape|child porn|cp trade)\\b", Pattern.CASE_INSENSITIVE);

	private static final Set<String> ABUSIVE = Set.of(
			"idiot", "moron", "stupid", "loser", "trash", "scum", "worthless", "pathetic", "shut up");

	private static final Pattern URL = Pattern.compile("https?://\\S+|www\\.\\S+", Pattern.CASE_INSENSITIVE);

	private static final Pattern CONTACT = Pattern.compile(
			"\\b(whatsapp|telegram|t\\.me/|paypal\\.me|cash ?app|\\+\\d{10,13})\\b", Pattern.CASE_INSENSITIVE);

	private static final Pattern SPAM_PHRASES = Pattern.compile(
			"\\b(free (money|crypto|followers)|click here|earn \\$?\\d+|100% guaranteed|dm me to earn)\\b",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern REPEATED_CHARS = Pattern.compile("(.)\\1{7,}");

	@Override
	public ModerationVerdict analyze(String text) {
		if (text == null || text.isBlank()) {
			return ModerationVerdict.allow();
		}

		List<String> reasons = new ArrayList<>();
		double score = 0.0;

		if (SEVERE.matcher(text).find()) {
			score += 0.9;
			reasons.add("SEVERE_HARM");
		}

		int abusiveHits = countAbusiveWords(text);
		if (abusiveHits > 0) {
			score += Math.min(0.25 * abusiveHits, 0.6);
			reasons.add("TOXICITY");
		}

		int links = countMatches(URL, text);
		if (links >= 3) {
			score += 0.35;
			reasons.add("SPAM_LINKS");
		}

		if (SPAM_PHRASES.matcher(text).find()) {
			score += 0.4;
			reasons.add("SPAM_PHRASING");
		}

		if (CONTACT.matcher(text).find() && links > 0) {
			score += 0.2;
			reasons.add("OFF_PLATFORM_SOLICITATION");
		}

		if (REPEATED_CHARS.matcher(text).find()) {
			score += 0.15;
			reasons.add("CHARACTER_FLOODING");
		}

		if (isShouting(text)) {
			score += 0.1;
			reasons.add("ALL_CAPS");
		}

		double bounded = Math.min(score, 1.0);
		ModerationAction action = bounded >= BLOCK_THRESHOLD
				? ModerationAction.BLOCK
				: bounded >= FLAG_THRESHOLD ? ModerationAction.FLAG : ModerationAction.ALLOW;
		return new ModerationVerdict(action, round(bounded), List.copyOf(reasons));
	}

	private int countAbusiveWords(String text) {
		String lower = text.toLowerCase(Locale.ROOT);
		int hits = 0;
		for (String word : ABUSIVE) {
			if (Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(lower).find()) {
				hits++;
			}
		}
		return hits;
	}

	/** Only counts as shouting once there is enough text for it to be deliberate. */
	private boolean isShouting(String text) {
		String letters = text.replaceAll("[^A-Za-z]", "");
		if (letters.length() < 20) {
			return false;
		}
		long upper = letters.chars().filter(Character::isUpperCase).count();
		return (double) upper / letters.length() > 0.8;
	}

	private int countMatches(Pattern pattern, String text) {
		Matcher matcher = pattern.matcher(text);
		int count = 0;
		while (matcher.find()) {
			count++;
		}
		return count;
	}

	private double round(double value) {
		return Math.round(value * 100.0) / 100.0;
	}
}
