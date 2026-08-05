/**
 * Likes, dislikes and bookmarks across every content type.
 *
 * <p>Not in the blueprint's module list, but its feature list and PostgreSQL
 * data strategy both call for likes and bookmarks. They are deliberately not
 * folded into {@code post}, {@code video} or {@code comment}: the same reaction
 * table has to serve all of them, and putting it inside any one content module
 * would make the other five depend on that module.
 */
package com.anvorax.engagement;
