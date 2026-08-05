package com.anvorax.comment.service;

import com.anvorax.comment.dto.CommentResponse;
import com.anvorax.comment.dto.CreateCommentRequest;
import com.anvorax.comment.dto.UpdateCommentRequest;
import com.anvorax.comment.entity.Comment;
import com.anvorax.comment.repository.CommentRepository;
import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.ContentType;
import com.anvorax.common.util.TextParser;
import com.anvorax.engagement.service.EngagementService;
import com.anvorax.engagement.service.EngagementService.ViewerState;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.moderation.model.ModerationVerdict;
import com.anvorax.moderation.service.ModerationGate;
import com.anvorax.profile.service.AudienceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommentService {

	private static final int REPLY_PREVIEW = 3;

	private final CommentRepository commentRepository;
	private final ContentIndex contentIndex;
	private final ModerationGate moderationGate;
	private final EngagementService engagementService;
	private final AudienceService audienceService;
	private final ApplicationEventPublisher events;

	public CommentResponse create(IdentityContext identity, ContentType targetType, String targetId,
			CreateCommentRequest request) {
		contentIndex.requireExists(targetType, targetId);
		ModerationVerdict verdict = moderationGate.check(request.text());

		Comment parent = null;
		int depth = 0;
		String rootId = null;
		if (request.parentCommentId() != null) {
			parent = requireComment(request.parentCommentId());
			if (!parent.getTargetId().equals(targetId)) {
				throw new BusinessException(HttpStatus.BAD_REQUEST, "PARENT_MISMATCH",
						"The parent comment belongs to different content");
			}
			depth = parent.getDepth() + 1;
			if (depth > Comment.MAX_DEPTH) {
				throw new BusinessException(HttpStatus.BAD_REQUEST, "REPLY_TOO_DEEP",
						"Replies can only be nested " + Comment.MAX_DEPTH + " levels deep");
			}
			rootId = parent.getRootCommentId() != null ? parent.getRootCommentId() : parent.getId();
		}

		Comment comment = Comment.builder()
				.author(Author.from(identity))
				.targetType(targetType)
				.targetId(targetId)
				.text(request.text())
				.parentCommentId(parent == null ? null : parent.getId())
				.rootCommentId(rootId)
				.depth(depth)
				.mentions(new ArrayList<>(TextParser.mentions(request.text())))
				.flagged(verdict.flagged())
				.moderationScore(verdict.score())
				.moderationReasons(new ArrayList<>(verdict.reasons()))
				.build();

		Comment saved = commentRepository.save(comment);
		if (rootId == null) {
			saved.setRootCommentId(saved.getId());
			saved = commentRepository.save(saved);
		}

		contentIndex.increment(targetType, targetId, ContentIndex.COMMENT_COUNT, 1);
		if (parent != null) {
			parent.setReplyCount(parent.getReplyCount() + 1);
			commentRepository.save(parent);
		}

		publishSideEffects(identity, saved, parent, targetType, targetId);
		return toResponse(identity, saved, null, List.of());
	}

	public CommentResponse update(IdentityContext identity, String commentId, UpdateCommentRequest request) {
		Comment comment = requireComment(commentId);
		audienceService.requireOwner(identity, comment.getAuthor());
		ModerationVerdict verdict = moderationGate.check(request.text());
		comment.setText(request.text());
		comment.setMentions(new ArrayList<>(TextParser.mentions(request.text())));
		comment.setFlagged(verdict.flagged());
		comment.setModerationScore(verdict.score());
		comment.setModerationReasons(new ArrayList<>(verdict.reasons()));
		comment.setEdited(true);
		return toResponse(identity, commentRepository.save(comment), null, List.of());
	}

	/**
	 * Soft delete keeps the node in the tree so its replies stay reachable; the
	 * text and author are cleared on read.
	 */
	public void delete(IdentityContext identity, String commentId) {
		Comment comment = requireComment(commentId);
		audienceService.requireOwner(identity, comment.getAuthor());
		comment.setDeleted(true);
		comment.setText(null);
		commentRepository.save(comment);
		contentIndex.increment(comment.getTargetType(), comment.getTargetId(), ContentIndex.COMMENT_COUNT, -1);
		engagementService.purgeContent(ContentType.COMMENT, commentId);
		if (comment.getParentCommentId() != null) {
			commentRepository.findById(comment.getParentCommentId()).ifPresent(parent -> {
				parent.setReplyCount(Math.max(parent.getReplyCount() - 1, 0));
				commentRepository.save(parent);
			});
		}
	}

	/** Only the owner of the commented-on content may pin. */
	public CommentResponse pin(IdentityContext identity, String commentId, boolean pinned) {
		Comment comment = requireComment(commentId);
		UUID contentOwner = contentIndex.ownerActorId(comment.getTargetType(), comment.getTargetId())
				.orElseThrow(() -> ResourceNotFoundException.of(comment.getTargetType().name(),
						comment.getTargetId()));
		if (!audienceService.isOwn(identity, contentOwner)) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "NOT_CONTENT_OWNER",
					"Only the author of the content can pin comments on it");
		}
		if (pinned) {
			commentRepository.findByTargetTypeAndTargetIdAndPinnedTrueAndDeletedFalse(
					comment.getTargetType(), comment.getTargetId()).forEach(other -> {
						other.setPinned(false);
						commentRepository.save(other);
					});
		}
		comment.setPinned(pinned);
		return toResponse(identity, commentRepository.save(comment), null, List.of());
	}

	/**
	 * Top-level comments with a short preview of each one's replies — what a
	 * comment section actually renders on first paint.
	 */
	public PageResponse<CommentResponse> forContent(IdentityContext identity, ContentType targetType, String targetId,
			SortOrder order, Pageable pageable) {
		Pageable sorted = org.springframework.data.domain.PageRequest.of(
				pageable.getPageNumber(), pageable.getPageSize(), order.sort());
		Page<Comment> page = commentRepository
				.findByTargetTypeAndTargetIdAndParentCommentIdIsNullAndDeletedFalse(targetType, targetId, sorted);

		Map<String, ViewerState> states = viewerStates(identity, page.getContent());
		return PageResponse.from(page.map(comment -> toResponse(identity, comment, states.get(comment.getId()),
				previewReplies(identity, comment))));
	}

	public PageResponse<CommentResponse> replies(IdentityContext identity, String commentId, Pageable pageable) {
		Page<Comment> page = commentRepository.findByParentCommentIdAndDeletedFalseOrderByCreatedAtAsc(commentId,
				pageable);
		Map<String, ViewerState> states = viewerStates(identity, page.getContent());
		return PageResponse.from(page.map(reply ->
				toResponse(identity, reply, states.get(reply.getId()), List.of())));
	}

	/** The entire subtree under one top-level comment, ordered for display. */
	public List<CommentResponse> thread(IdentityContext identity, String rootCommentId) {
		List<Comment> comments = commentRepository
				.findByRootCommentIdAndDeletedFalseOrderByCreatedAtAsc(rootCommentId);
		Map<String, ViewerState> states = viewerStates(identity, comments);
		return comments.stream()
				.sorted(Comparator.comparingInt(Comment::getDepth).thenComparing(Comment::getCreatedAt))
				.map(comment -> toResponse(identity, comment, states.get(comment.getId()), List.of()))
				.toList();
	}

	public PageResponse<CommentResponse> byAuthor(IdentityContext identity, String actorId, Pageable pageable) {
		Page<Comment> page = commentRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId,
				pageable);
		Map<String, ViewerState> states = viewerStates(identity, page.getContent());
		return PageResponse.from(page.map(comment ->
				toResponse(identity, comment, states.get(comment.getId()), List.of())));
	}

	public Comment requireComment(String commentId) {
		return commentRepository.findById(commentId)
				.orElseThrow(() -> ResourceNotFoundException.of("Comment", commentId));
	}

	public enum SortOrder {
		NEWEST, OLDEST, TOP;

		Sort sort() {
			return switch (this) {
				case NEWEST -> Sort.by(Sort.Direction.DESC, "pinned", "createdAt");
				case OLDEST -> Sort.by(Sort.Direction.DESC, "pinned").and(Sort.by(Sort.Direction.ASC, "createdAt"));
				case TOP -> Sort.by(Sort.Direction.DESC, "pinned", "likeCount", "createdAt");
			};
		}
	}

	private List<CommentResponse> previewReplies(IdentityContext identity, Comment root) {
		if (root.getReplyCount() == 0) {
			return List.of();
		}
		return commentRepository
				.findTop3ByRootCommentIdAndDeletedFalseAndParentCommentIdNotNullOrderByCreatedAtAsc(root.getId())
				.stream()
				.limit(REPLY_PREVIEW)
				.map(reply -> toResponse(identity, reply, null, List.of()))
				.toList();
	}

	private Map<String, ViewerState> viewerStates(IdentityContext identity, List<Comment> comments) {
		if (identity == null || comments.isEmpty()) {
			return Map.of();
		}
		return engagementService.viewerStates(identity.userId(), ContentType.COMMENT,
				comments.stream().map(Comment::getId).collect(Collectors.toList()));
	}

	private CommentResponse toResponse(IdentityContext identity, Comment comment, ViewerState state,
			List<CommentResponse> replies) {
		boolean liked = state != null && state.liked();
		boolean disliked = state != null && state.reaction() != null && !liked;
		boolean own = identity != null && comment.getAuthor() != null
				&& identity.actorId().toString().equals(comment.getAuthor().getActorId());
		return new CommentResponse(
				comment.getId(),
				comment.isDeleted() ? null : AuthorView.from(comment.getAuthor()),
				comment.getTargetType(),
				comment.getTargetId(),
				comment.isDeleted() ? null : comment.getText(),
				comment.getParentCommentId(),
				comment.getRootCommentId(),
				comment.getDepth(),
				comment.getMentions(),
				comment.getLikeCount(),
				comment.getDislikeCount(),
				comment.getReplyCount(),
				comment.isPinned(),
				comment.isEdited(),
				comment.isFlagged(),
				comment.getCreatedAt(),
				liked,
				disliked,
				own,
				replies);
	}

	private void publishSideEffects(IdentityContext identity, Comment comment, Comment parent, ContentType targetType,
			String targetId) {
		UUID notifyActor = parent != null && parent.getAuthor() != null
				? UUID.fromString(parent.getAuthor().getActorId())
				: contentIndex.ownerActorId(targetType, targetId).orElse(null);
		if (notifyActor != null) {
			events.publishEvent(new DomainEvents.CommentCreated(identity.actorId(), identity.displayHandle(),
					notifyActor, targetType, targetId, comment.getId(),
					TextParser.excerpt(comment.getText(), 120)));
		}
		if (!comment.getMentions().isEmpty()) {
			events.publishEvent(new DomainEvents.UsersMentioned(identity.actorId(), identity.displayHandle(),
					comment.getMentions(), ContentType.COMMENT, comment.getId()));
		}
	}
}
