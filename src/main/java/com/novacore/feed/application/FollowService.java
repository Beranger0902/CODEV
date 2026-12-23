package com.novacore.feed.application;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import com.novacore.feed.application.FeedViews.MemberCard;
import com.novacore.feed.application.FeedViews.NetworkView;
import com.novacore.feed.domain.Follow;
import com.novacore.feed.domain.FollowRepository;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Abonnements entre membres : suivre, ne plus suivre, abonnés et abonnements. */
@Service
@Transactional
public class FollowService {

	private final FollowRepository follows;

	private final Accounts accounts;

	private final Notifier notifier;

	private final Clock clock;

	FollowService(FollowRepository follows, Accounts accounts, Notifier notifier, Clock clock) {
		this.follows = follows;
		this.accounts = accounts;
		this.notifier = notifier;
		this.clock = clock;
	}

	public NetworkView follow(String username, Viewer viewer) {
		AccountSummary target = loadActive(username);
		if (viewer.is(target.id())) {
			throw ApiException.badRequest("CANNOT_FOLLOW_SELF", "Vous ne pouvez pas vous suivre vous-même.");
		}
		Follow.Key key = new Follow.Key(viewer.id(), target.id());
		if (!follows.existsById(key)) {
			follows.save(new Follow(viewer.id(), target.id(), clock.instant()));
			accounts.findById(viewer.id()).ifPresent(follower -> notifier.notify(new Notice(target.id(), viewer.id(),
					"NEW_FOLLOWER", follower.displayName() + " vous suit", null, "/profiles/" + follower.username())));
		}
		follows.flush();
		return network(target, viewer);
	}

	public NetworkView unfollow(String username, Viewer viewer) {
		AccountSummary target = loadActive(username);
		follows.deleteById(new Follow.Key(viewer.id(), target.id()));
		follows.flush();
		return network(target, viewer);
	}

	@Transactional(readOnly = true)
	public NetworkView network(String username, Viewer viewer) {
		return network(loadActive(username), viewer);
	}

	/** Abonnés d'un membre (comptes actifs uniquement), du plus récent au plus ancien. */
	@Transactional(readOnly = true)
	public Page<MemberCard> followers(String username, Pageable pageable) {
		AccountSummary target = loadActive(username);
		return cards(follows.followersOf(target.id(), pageable), f -> f.getId().followerId(), pageable);
	}

	@Transactional(readOnly = true)
	public Page<MemberCard> following(String username, Pageable pageable) {
		AccountSummary target = loadActive(username);
		return cards(follows.followingOf(target.id(), pageable), f -> f.getId().followeeId(), pageable);
	}

	private NetworkView network(AccountSummary target, Viewer viewer) {
		boolean followed = viewer.isAuthenticated() && follows.existsById(new Follow.Key(viewer.id(), target.id()));
		boolean followsBack = viewer.isAuthenticated()
				&& follows.existsById(new Follow.Key(target.id(), viewer.id()));
		return new NetworkView(target.id(), target.username(), follows.countFollowers(target.id()),
				follows.countFollowing(target.id()), followed, followsBack);
	}

	private Page<MemberCard> cards(Page<Follow> page, Function<Follow, UUID> member, Pageable pageable) {
		List<MemberCard> cards = page.getContent()
			.stream()
			.map(f -> accounts.findById(member.apply(f))
				.filter(AccountSummary::active)
				.map(a -> new MemberCard(a.id(), a.username(), a.displayName(), f.getCreatedAt())))
			.flatMap(Optional::stream)
			.toList();
		return new PageImpl<>(cards, pageable, page.getTotalElements());
	}

	private AccountSummary loadActive(String username) {
		return accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
	}

}
