package com.novacore.feed.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostCategory;
import com.novacore.feed.domain.PostType;
import com.novacore.feed.domain.PostVisibility;
import org.junit.jupiter.api.Test;

class PostVisibilityTest {

	private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

	private final UUID author = UUID.randomUUID();

	private final Viewer authorViewer = new Viewer(author, false);

	private final Viewer member = new Viewer(UUID.randomUUID(), false);

	private Post post(PostVisibility visibility, boolean publish) {
		Post post = Post.draft(author, NOW);
		post.updateContent("Bonjour", PostCategory.GENERAL, visibility, null, null, null, false, List.of(), NOW);
		if (publish) {
			post.publish(NOW);
		}
		return post;
	}

	@Test
	void typeIsDerivedFromContent() {
		Post post = Post.draft(author, NOW);
		post.updateContent("Texte", PostCategory.GENERAL, PostVisibility.PUBLIC, null, null, null, false, List.of(), NOW);
		assertThat(post.getType()).isEqualTo(PostType.TEXT);
		post.updateContent(null, PostCategory.GENERAL, PostVisibility.PUBLIC, "https://spring.io", null, null, false,
				List.of(), NOW);
		assertThat(post.getType()).isEqualTo(PostType.LINK);
		post.updateContent(null, PostCategory.GENERAL, PostVisibility.PUBLIC, "https://spring.io", null, null, true,
				List.of(), NOW);
		assertThat(post.getType()).isEqualTo(PostType.IMAGE);
		post.updateContent(null, PostCategory.GENERAL, PostVisibility.PUBLIC, null, null, UUID.randomUUID(), true,
				List.of(), NOW);
		assertThat(post.getType()).isEqualTo(PostType.PROJECT);
	}

	@Test
	void draftsAreForTheirAuthorOnly() {
		Post draft = post(PostVisibility.PUBLIC, false);
		assertThat(FeedAssembler.canView(draft, authorViewer, true)).isTrue();
		assertThat(FeedAssembler.canView(draft, member, true)).isFalse();
		assertThat(draft.getEditedAt()).isNull();
	}

	@Test
	void membersOnlyPostsNeedALoggedInReader() {
		Post post = post(PostVisibility.MEMBERS_ONLY, true);
		assertThat(FeedAssembler.canView(post, Viewer.ANONYMOUS, true)).isFalse();
		assertThat(FeedAssembler.canView(post, member, true)).isTrue();
	}

	@Test
	void hiddenPostsAndInactiveAuthorsDisappearForOthers() {
		Post post = post(PostVisibility.PUBLIC, true);
		assertThat(FeedAssembler.canView(post, Viewer.ANONYMOUS, false)).isFalse();
		post.pin(NOW);
		post.hideByModeration();
		assertThat(post.getPinnedAt()).isNull();
		assertThat(FeedAssembler.canView(post, member, true)).isFalse();
		assertThat(FeedAssembler.canView(post, authorViewer, true)).isTrue();
	}

	@Test
	void editingAPublishedPostIsMarked() {
		Post post = post(PostVisibility.PUBLIC, true);
		post.updateContent("Corrigé", PostCategory.NEWS, PostVisibility.PUBLIC, null, null, null, false, List.of(),
				NOW.plusSeconds(60));
		assertThat(post.getEditedAt()).isEqualTo(NOW.plusSeconds(60));
	}

	@Test
	void aShareKeepsOnlyItsComment() {
		Post share = Post.share(author, UUID.randomUUID(), "À lire", PostVisibility.PUBLIC, NOW);
		assertThat(share.getType()).isEqualTo(PostType.SHARE);
		assertThat(share.isPublished()).isTrue();
		share.updateContent("Vraiment à lire", PostCategory.GENERAL, PostVisibility.PUBLIC, "https://x.org", null,
				UUID.randomUUID(), true, List.of(), NOW);
		assertThat(share.getType()).isEqualTo(PostType.SHARE);
		assertThat(share.getLinkUrl()).isNull();
		assertThat(share.getBody()).isEqualTo("Vraiment à lire");
	}

}
