package com.anvorax.celebrity.entity;

/**
 * The audience actions that count toward the celebrity score, and what each is
 * worth.
 *
 * <p>The weights encode effort: a view is nearly free, a like costs a tap, a
 * comment costs a sentence, and following someone is a standing commitment. A
 * creator with one viral clip and no comments should not outrank one whose
 * audience actually shows up, which is what the spread between 1 and 12 buys.
 */
public enum SignalType {

	VIEW(1),
	LIKE(5),
	COMMENT(3),
	FOLLOW(8),
	SUBSCRIBE(12);

	private final int weight;

	SignalType(int weight) {
		this.weight = weight;
	}

	public int weight() {
		return weight;
	}
}
