package com.novacore.feed.api;

import com.novacore.feed.application.FeedViews.MemberCard;
import com.novacore.feed.application.FeedViews.NetworkView;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.application.FollowService;
import com.novacore.feed.application.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Réseau d'un membre : publications sur son profil, abonnés, abonnements, suivre. */
@RestController
@RequestMapping("/api/v1/users/{username}")
@Tag(name = "Réseau")
class NetworkController {

	private final FollowService follows;

	private final PostService posts;

	NetworkController(FollowService follows, PostService posts) {
		this.follows = follows;
		this.posts = posts;
	}

	@Operation(summary = "Publications d'un membre (épinglées en tête)")
	@GetMapping("/posts")
	Page<PostView> posts(@PathVariable String username, @AuthenticationPrincipal @Nullable Jwt jwt,
			@PageableDefault(size = 20) Pageable pageable) {
		return posts.profilePosts(username, Viewers.of(jwt), pageable);
	}

	@Operation(summary = "Compteurs d'abonnés et d'abonnements, relation avec le lecteur")
	@GetMapping("/network")
	NetworkView network(@PathVariable String username, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return follows.network(username, Viewers.of(jwt));
	}

	@Operation(summary = "Suivre ce membre")
	@PutMapping("/follow")
	NetworkView follow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
		return follows.follow(username, Viewers.of(jwt));
	}

	@Operation(summary = "Ne plus suivre ce membre")
	@DeleteMapping("/follow")
	NetworkView unfollow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
		return follows.unfollow(username, Viewers.of(jwt));
	}

	@Operation(summary = "Abonnés")
	@GetMapping("/followers")
	Page<MemberCard> followers(@PathVariable String username, @PageableDefault(size = 50) Pageable pageable) {
		return follows.followers(username, pageable);
	}

	@Operation(summary = "Abonnements")
	@GetMapping("/following")
	Page<MemberCard> following(@PathVariable String username, @PageableDefault(size = 50) Pageable pageable) {
		return follows.following(username, pageable);
	}

}
