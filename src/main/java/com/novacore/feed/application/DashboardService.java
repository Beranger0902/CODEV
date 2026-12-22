package com.novacore.feed.application;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.novacore.feed.application.FeedViews.Dashboard;
import com.novacore.feed.application.FeedViews.NetworkStats;
import com.novacore.feed.application.FeedViews.PostStats;
import com.novacore.feed.application.FeedViews.ProjectLine;
import com.novacore.feed.application.FeedViews.ProjectStats;
import com.novacore.feed.application.FeedViews.QaStatsView;
import com.novacore.feed.domain.FollowRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.PostStatus;
import com.novacore.project.ProjectContribution;
import com.novacore.project.Projects;
import com.novacore.qa.QaActivity;
import com.novacore.qa.QaActivity.QaStats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tableau de bord du membre : ses publications et leur écho, son réseau, ses projets en cours et son
 * activité d'entraide. Communautés (§6) et notifications (§9) s'y ajouteront avec leurs modules.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

	private static final Set<String> FINISHED = Set.of("COMPLETED", "ARCHIVED");

	private static final int ACTIVE_PROJECTS_SHOWN = 5;

	private final PostRepository posts;

	private final FollowRepository follows;

	private final Projects projects;

	private final QaActivity qa;

	DashboardService(PostRepository posts, FollowRepository follows, Projects projects, QaActivity qa) {
		this.posts = posts;
		this.follows = follows;
		this.projects = projects;
		this.qa = qa;
	}

	public Dashboard of(Viewer viewer) {
		UUID me = viewer.id();
		PostStats postStats = new PostStats(posts.countByAuthorIdAndStatus(me, PostStatus.PUBLISHED),
				posts.countByAuthorIdAndStatus(me, PostStatus.DRAFT), posts.reactionsReceived(me),
				posts.commentsReceived(me));
		List<ProjectContribution> mine = projects.contributionsOf(me, me);
		List<ProjectLine> active = mine.stream()
			.filter(p -> !FINISHED.contains(p.status()))
			.limit(ACTIVE_PROJECTS_SHOWN)
			.map(p -> new ProjectLine(p.projectId(), p.name(), p.status(), p.role(), p.completedTasks()))
			.toList();
		QaStats stats = qa.statsOf(me);
		return new Dashboard(postStats, new NetworkStats(follows.countFollowers(me), follows.countFollowing(me)),
				new ProjectStats(mine.size(), active),
				new QaStatsView(stats.questions(), stats.answers(), stats.acceptedAnswers()));
	}

}
