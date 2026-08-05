package com.anvorax.community.service;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.community.entity.ChannelMembership;
import com.anvorax.community.entity.Community;
import com.anvorax.community.entity.CommunityChannel;
import com.anvorax.community.entity.CommunityMembership;
import com.anvorax.community.model.CommunityModels;
import com.anvorax.community.model.CommunityModels.ChannelResponse;
import com.anvorax.community.model.CommunityModels.CommunityResponse;
import com.anvorax.community.model.CommunityModels.CommunityRole;
import com.anvorax.community.model.CommunityModels.CommunityVisibility;
import com.anvorax.community.model.CommunityModels.CreateChannelRequest;
import com.anvorax.community.model.CommunityModels.CreateCommunityRequest;
import com.anvorax.community.model.CommunityModels.MembershipResponse;
import com.anvorax.community.repository.ChannelMembershipRepository;
import com.anvorax.community.repository.CommunityChannelRepository;
import com.anvorax.community.repository.CommunityMembershipRepository;
import com.anvorax.community.repository.CommunityRepository;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.service.ActorResolver;
import com.anvorax.common.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommunityService {

	private final CommunityRepository communityRepository;
	private final CommunityChannelRepository communityChannelRepository;
	private final CommunityMembershipRepository communityMembershipRepository;
	private final ChannelMembershipRepository channelMembershipRepository;
	private final ActorResolver actorResolver;
	private final AuditService auditService;

	@Transactional(readOnly = true)
	public Page<CommunityResponse> search(IdentityContext viewer, String query, Pageable pageable) {
		Page<Community> page = query == null || query.isBlank()
				? communityRepository.findByDeletedFalseOrderByCreatedAtDesc(pageable)
				: communityRepository.findByNameContainingIgnoreCaseAndDeletedFalseOrderByCreatedAtDesc(query, pageable);
		return page.map(community -> toCommunityResponse(viewer, community));
	}

	@Transactional(readOnly = true)
	public CommunityResponse getBySlug(IdentityContext viewer, String slug) {
		return communityRepository.findBySlugIgnoreCaseAndDeletedFalse(slug)
				.map(community -> toCommunityResponse(viewer, community))
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "COMMUNITY_NOT_FOUND", "Community not found"));
	}

	@Transactional
	public CommunityResponse create(IdentityContext viewer, CreateCommunityRequest request) {
		String slug = slugify(request.name());
		if (communityRepository.findBySlugIgnoreCaseAndDeletedFalse(slug).isPresent()) {
			throw new BusinessException(HttpStatus.CONFLICT, "COMMUNITY_EXISTS", "That community already exists");
		}
		Community community = Community.builder()
				.slug(slug)
				.name(request.name())
				.description(request.description())
				.avatarUrl(request.avatarUrl())
				.ownerUserId(viewer.userId())
				.visibility(request.visibility() == null ? CommunityVisibility.PUBLIC : request.visibility())
				.build();
		Community saved = communityRepository.save(community);
		communityMembershipRepository.save(CommunityMembership.builder()
				.communityId(saved.getId())
				.memberUserId(viewer.userId())
				.role(CommunityRole.OWNER)
				.subscribed(true)
				.build());
		auditService.record(viewer.userId(), "COMMUNITY_CREATED", "Community", saved.getId().toString(), null);
		return toCommunityResponse(viewer, saved);
	}

	@Transactional
public MembershipResponse join(IdentityContext viewer, String slug) {
		Community community = requireCommunity(slug);
		CommunityMembership membership = communityMembershipRepository.findByCommunityIdAndMemberUserId(community.getId(), viewer.userId())
				.orElseGet(() -> CommunityMembership.builder()
						.communityId(community.getId())
						.memberUserId(viewer.userId())
						.role(CommunityRole.MEMBER)
						.subscribed(true)
						.build());
		CommunityMembership saved = communityMembershipRepository.save(membership);
		auditService.record(viewer.userId(), "COMMUNITY_JOINED", "Community", community.getId().toString(), null);
		return toMembershipResponse(saved);
	}

	@Transactional
public MembershipResponse leave(IdentityContext viewer, String slug) {
		Community community = requireCommunity(slug);
		CommunityMembership membership = communityMembershipRepository.findByCommunityIdAndMemberUserId(community.getId(), viewer.userId())
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "MEMBERSHIP_NOT_FOUND", "You are not a member of this community"));
		communityMembershipRepository.delete(membership);
		auditService.record(viewer.userId(), "COMMUNITY_LEFT", "Community", community.getId().toString(), null);
		return toMembershipResponse(membership);
	}

	@Transactional(readOnly = true)
	public List<ChannelResponse> listChannels(IdentityContext viewer, String slug) {
		Community community = requireCommunity(slug);
		return communityChannelRepository.findByCommunityIdAndDeletedFalseOrderByCreatedAtAsc(community.getId()).stream()
				.map(channel -> toChannelResponse(viewer, channel))
				.toList();
	}

	@Transactional
public ChannelResponse createChannel(IdentityContext viewer, String slug, CreateChannelRequest request) {
		Community community = requireCommunity(slug);
		requireOwner(viewer, community);
		String channelSlug = slugify(request.name());
		CommunityChannel channel = CommunityChannel.builder()
				.communityId(community.getId())
				.slug(channelSlug)
				.name(request.name())
				.description(request.description())
				.kind(request.kind() == null ? CommunityModels.ChannelKind.TEXT : request.kind())
				.createdByUserId(viewer.userId())
				.build();
		CommunityChannel saved = communityChannelRepository.save(channel);
		auditService.record(viewer.userId(), "COMMUNITY_CHANNEL_CREATED", "CommunityChannel", saved.getId().toString(), null);
		return toChannelResponse(viewer, saved);
	}

	@Transactional
public ChannelResponse joinChannel(IdentityContext viewer, String slug, String channelSlug) {
		CommunityChannel channel = requireChannel(slug, channelSlug);
		ensureCommunityMember(viewer, channel.getCommunityId());
		ChannelMembership membership = channelMembershipRepository.findByChannelIdAndMemberUserId(channel.getId(), viewer.userId())
				.orElseGet(() -> ChannelMembership.builder()
						.channelId(channel.getId())
						.memberUserId(viewer.userId())
						.subscribed(true)
						.build());
		channelMembershipRepository.save(membership);
		return toChannelResponse(viewer, channel);
	}

	@Transactional
public ChannelResponse leaveChannel(IdentityContext viewer, String slug, String channelSlug) {
		CommunityChannel channel = requireChannel(slug, channelSlug);
		channelMembershipRepository.findByChannelIdAndMemberUserId(channel.getId(), viewer.userId())
				.ifPresent(channelMembershipRepository::delete);
		return toChannelResponse(viewer, channel);
	}

	@Transactional(readOnly = true)
	public MembershipResponse membership(IdentityContext viewer, String slug) {
		Community community = requireCommunity(slug);
		return communityMembershipRepository.findByCommunityIdAndMemberUserId(community.getId(), viewer.userId())
				.map(this::toMembershipResponse)
				.orElse(new MembershipResponse(community.getId(), viewer.userId(), null, false, false));
	}

	private Community requireCommunity(String slug) {
		return communityRepository.findBySlugIgnoreCaseAndDeletedFalse(slug)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "COMMUNITY_NOT_FOUND", "Community not found"));
	}

	private CommunityChannel requireChannel(String communitySlug, String channelSlug) {
		Community community = requireCommunity(communitySlug);
		return communityChannelRepository.findByCommunityIdAndSlugIgnoreCaseAndDeletedFalse(community.getId(), channelSlug)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CHANNEL_NOT_FOUND", "Channel not found"));
	}

	private void requireOwner(IdentityContext viewer, Community community) {
		if (!community.getOwnerUserId().equals(viewer.userId())) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "NOT_OWNER", "You can only manage your own community");
		}
	}

	private void ensureCommunityMember(IdentityContext viewer, UUID communityId) {
		if (!communityMembershipRepository.existsByCommunityIdAndMemberUserId(communityId, viewer.userId())) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "NOT_MEMBER", "Join the community first");
		}
	}

	private CommunityResponse toCommunityResponse(IdentityContext viewer, Community community) {
		CommunityMembership membership = communityMembershipRepository.findByCommunityIdAndMemberUserId(community.getId(), viewer.userId()).orElse(null);
		return new CommunityResponse(
				community.getId(),
				slugify(community.getSlug()),
				community.getName(),
				community.getDescription(),
				community.getAvatarUrl(),
				community.getVisibility(),
				community.getOwnerUserId(),
				actorResolver.describe(community.getOwnerUserId()).map(ActorResolver.ActorView::handle).orElse(null),
				communityMembershipRepository.countByCommunityId(community.getId()),
				communityChannelRepository.countByCommunityIdAndDeletedFalse(community.getId()),
				membership != null,
				membership == null ? null : membership.getRole());
	}

	private ChannelResponse toChannelResponse(IdentityContext viewer, CommunityChannel channel) {
		boolean member = channelMembershipRepository.findByChannelIdAndMemberUserId(channel.getId(), viewer.userId()).isPresent();
		return new ChannelResponse(channel.getId(), channel.getSlug(), channel.getCommunityId(), channel.getName(),
				channel.getDescription(), channel.getKind(), channelMembershipRepository.countByChannelId(channel.getId()), member);
	}

	private MembershipResponse toMembershipResponse(CommunityMembership membership) {
		return new MembershipResponse(membership.getCommunityId(), membership.getMemberUserId(), membership.getRole(),
				membership.isSubscribed(), membership.isMuted());
	}

	private String slugify(String value) {
		return value == null ? null : value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
	}
}