/**
 * Platform Celebrity — a single rotating spotlight for whoever the audience is
 * lifting up right now.
 *
 * <p>Every deliberate act of appreciation (a like, a comment, a view, a follow)
 * is written here as a weighted {@code EngagementSignal} tagged with the actor
 * who <em>earned</em> it. A scheduled pass sums the last 24 hours with an
 * exponential decay, ranks creators, and crowns the leader. The crown moves on
 * its own as the numbers move — nobody assigns it.
 *
 * <p>The reason it is a separate module rather than a query over {@code
 * reactions}: a reaction row records who <em>gave</em> the like, not who
 * received it. Answering "who was most liked today" from that table means
 * joining every reaction back to Mongo to discover its author. Capturing the
 * owner at write time turns that into one indexed scan.
 */
package com.anvorax.celebrity;
