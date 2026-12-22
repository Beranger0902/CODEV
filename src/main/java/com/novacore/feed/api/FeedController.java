package com.novacore.feed.api;

import java.util.UUID;

import com.novacore.feed.application.DashboardService;
import com.novacore.feed.application.FeedInputs.FeedQuery;
import com.novacore.feed.application.FeedService;
import com.novacore.feed.application.FeedViews.Dashboard;
import com.novacore.feed.application.FeedViews.FeedPage;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.application.InteractionService;
import com.novacore.feed.application.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Fil, tableau de bord, mes publications et mes favoris. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fil d'actualité")
class FeedController {

	private final FeedService feed;

	private final PostService posts;

	private final InteractionService interactions;

	private final DashboardService dashboard;

	FeedController(FeedService feed, PostService posts, InteractionService interactions, DashboardService dashboard) {
		this.feed = feed;
		this.posts = posts;
		this.interactions = interactions;
		this.dashboard = dashboard;
	}

	@Operation(summary = "Fil chronologique (scope ALL ou FOLLOWING ; filtres type, category, technologyId ; "
			+ "suite avec le curseur renvoyé)")
	@GetMapping("/feed")
	FeedPage feed(@AuthenticationPrincipal @Nullable Jwt jwt, @RequestParam(required = false) String scope,
			@RequestParam(required = false) String type, @RequestParam(required = false) String category,
			@RequestParam(required = false) UUID technologyId, @RequestParam(required = false) String cursor,
			@RequestParam(defaultValue = "20") int size) {
		return feed.timeline(Viewers.of(jwt), new FeedQuery(scope, type, category, technologyId, cursor, size));
	}

	@Operation(summary = "Tableau de bord : publications, réseau, projets, entraide")
	@GetMapping("/me/dashboard")
	Dashboard dashboard(@AuthenticationPrincipal Jwt jwt) {
		return dashboard.of(Viewers.of(jwt));
	}

	@Operation(summary = "Mes publications (status = PUBLISHED par défaut, ou DRAFT pour les brouillons)")
	@GetMapping("/me/posts")
	Page<PostView> myPosts(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String status,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return posts.myPosts(Viewers.of(jwt), status, pageable);
	}

	@Operation(summary = "Mes favoris")
	@GetMapping("/me/bookmarks")
	Page<PostView> bookmarks(@AuthenticationPrincipal Jwt jwt, @PageableDefault(size = 20) Pageable pageable) {
		return interactions.bookmarks(Viewers.of(jwt), pageable);
	}

}
