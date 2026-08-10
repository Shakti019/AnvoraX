package com.anvorax.common.content;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.ContentType;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A thin, type-agnostic window onto the Mongo content collections.
 *
 * <p>Cross-cutting features — likes, bookmarks, reports, notifications, search
 * — need to touch content of <em>any</em> type. Without this, each of them
 * would have to depend on all six content modules, and every new content type
 * would mean editing all of them. Instead they depend on {@link ContentType}
 * and this locator, and adding a content type is a one-line change here.
 *
 * <p>Counter mutations go through {@code $inc}, which is atomic server-side —
 * concurrent likes cannot lose each other.
 */
@Service
@RequiredArgsConstructor
public class ContentIndex {

	public static final String LIKE_COUNT = "likeCount";
	public static final String DISLIKE_COUNT = "dislikeCount";
	public static final String COMMENT_COUNT = "commentCount";
	public static final String VIEW_COUNT = "viewCount";
	public static final String BOOKMARK_COUNT = "bookmarkCount";
	public static final String SHARE_COUNT = "shareCount";

	private static final Map<ContentType, String> COLLECTIONS = new EnumMap<>(Map.of(
			ContentType.VIDEO, "videos",
			ContentType.SHORT, "shorts",
			ContentType.POST, "posts",
			ContentType.COMMENT, "comments",
			ContentType.STORY, "stories",
			ContentType.CHAT_MESSAGE, "chat_messages"));

	private final MongoTemplate mongoTemplate;

	public static ContentType parse(String raw) {
		try {
			return ContentType.valueOf(raw.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException | NullPointerException ex) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "UNKNOWN_CONTENT_TYPE",
					"Unknown content type: " + raw, ex);
		}
	}

	public String collectionOf(ContentType type) {
		String collection = COLLECTIONS.get(type);
		if (collection == null) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_CONTENT_TYPE",
					type + " is not a stored content type");
		}
		return collection;
	}

	public boolean exists(ContentType type, String contentId) {
		return mongoTemplate.exists(byId(contentId), collectionOf(type));
	}

	public void requireExists(ContentType type, String contentId) {
		if (!exists(type, contentId)) {
			throw ResourceNotFoundException.of(type.name(), contentId);
		}
	}

	public Optional<Document> findRaw(ContentType type, String contentId) {
		return Optional.ofNullable(mongoTemplate.findOne(byId(contentId), Document.class, collectionOf(type)));
	}

	/** The public actor the content is attributed to — a user id or an anonymous identity id. */
	public Optional<UUID> ownerActorId(ContentType type, String contentId) {
		return findRaw(type, contentId).map(this::readActorId);
	}

	public UUID readActorId(Document document) {
		Object author = document.get("author");
		if (author instanceof Document authorDoc) {
			String actorId = authorDoc.getString("actorId");
			if (actorId != null) {
				return UUID.fromString(actorId);
			}
		}
		return null;
	}

	public void increment(ContentType type, String contentId, String field, long delta) {
		if (delta == 0) {
			return;
		}
		mongoTemplate.updateFirst(byId(contentId), new Update().inc(field, delta), collectionOf(type));
	}

	private Query byId(String contentId) {
		return new Query(Criteria.where("_id").is(contentId));
	}
}
