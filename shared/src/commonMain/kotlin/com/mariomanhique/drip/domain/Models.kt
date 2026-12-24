package com.mariomanhique.drip.domain

enum class Category(val label: String, val emoji: String) {
    STREETWEAR("Streetwear", "🧢"),
    FORMAL("Formal", "🤵"),
    CASUAL("Casual", "👕"),
    MINIMALIST("Minimalist", "⬜"),
    VINTAGE("Vintage", "🕰️"),
    ACCESSORIES("Accessories", "⌚"),
    COLOUR("Colour", "🎨"),
    GYM("Gym", "🏋️"),
    WORK("Work", "💼"),
}

data class ProfileView(val viewerId: String, val at: Long)

data class User(
    val id: String,
    val handle: String,
    val displayName: String,
    val bio: String = "",
    val interests: Set<Category> = emptySet(),
    val country: String = "",
    val joinedOrder: Int = 0,
    val password: String = "",
    val joinedAt: Long = 0,
    val rating: Int = Rules.START_RATING,
    val ratedBattles: Int = 0,
    val flagged: Boolean = false,
    val followerCount: Int? = null,
    val followingCount: Int? = null,
    val votesCast: Int = 0,
    val showdownsStarted: Int = 0,
    val city: String = Rules.LAUNCH_CITY,
    val photoUri: String? = null,
    val pointsTotal: Int? = null,
    val paused: Boolean = false,
    val muteBattleVotes: Boolean = false,
    val premium: Boolean = false,
    val profileViewCount: Int = 0,
) {
    /** Drip Score stays hidden until enough rated battles make it meaningful. */
    val dripScore: Int? get() = if (ratedBattles >= Rules.MIN_RATED_BATTLES_FOR_SCORE) rating else null
}

data class Comment(
    val id: String, val authorId: String, val text: String, val at: Long = 0,
    val replyTo: String? = null, val likes: Set<String> = emptySet(), val edited: Boolean = false,
)

/** A photo is optional: without one the outfit is rendered from a colour palette + emoji. [photoUri] is a local file URI (offline mode) or a download URL. */
data class Outfit(
    val id: String,
    val authorId: String,
    val caption: String,
    val category: Category,
    val palette: List<Long>,
    val emoji: String,
    val createdAt: Long,
    val challengeId: String? = null,
    val propsFrom: Set<String> = emptySet(),
    val savedBy: Set<String> = emptySet(),
    val comments: List<Comment> = emptyList(),
    val hidden: Boolean = false,
    val constraintConfirmed: Boolean = false,
    val photoUri: String? = null,
    val archived: Boolean = false,
    val commentsDisabled: Boolean = false,
) {
    val props: Int get() = propsFrom.size
}

data class Challenge(
    val id: String,
    val title: String,
    val description: String,
    val rules: String,
    val category: Category? = null,
    val sponsor: String? = null,
    val closed: Boolean = false,
    val constraint: Constraint = Constraint.OPEN,
    val endsAt: Long? = null,
    val isPrivate: Boolean = false,
    val code: String? = null,
    val memberCount: Int = 0,
    val ownerId: String? = null,
    val memberIds: List<String> = emptyList(),
)

/** Division of a challenge. Price never decides a result; the constraint keeps the playing field level. */
enum class Constraint(val label: String, val pledge: String) {
    OPEN("Open", ""),
    BUDGET("Budget", "I spent no more than the budget on this look"),
    THRIFT("Thrift", "Every piece in this look is second-hand"),
    CLOSET("Closet only", "Everything here was already in my closet"),
}

enum class BattleStatus { WAITING, VOTING, CLOSED, VOID, UNDER_REVIEW }

/** Pairwise challenge pick: [winnerId] was preferred over [loserId]. */
data class ChallengeVote(val voterId: String, val challengeId: String, val winnerId: String, val loserId: String, val at: Long)

data class Vote(val voterId: String, val outfitId: String, val at: Long)

data class Battle(
    val id: String,
    val creatorId: String,
    val outfitAId: String,
    val outfitBId: String? = null,
    val status: BattleStatus = BattleStatus.WAITING,
    val createdAt: Long = 0,
    val matchedAt: Long? = null,
    val endsAt: Long? = null,
    val extended: Boolean = false,
    val votes: List<Vote> = emptyList(),
    val winnerOutfitId: String? = null,
    val draw: Boolean = false,
    val votesA: Int? = null,
    val votesB: Int? = null,
    val voteCount: Int = 0,
) {
    val closed: Boolean get() = status == BattleStatus.CLOSED
    val active: Boolean get() = status == BattleStatus.WAITING || status == BattleStatus.VOTING || status == BattleStatus.UNDER_REVIEW
    fun hasVoted(userId: String) = votes.any { it.voterId == userId }
}

enum class ReportTarget { OUTFIT, USER, COMMENT }
enum class ReportStatus { OPEN, DISMISSED, ACTIONED }

data class Report(
    val id: String,
    val reporterId: String,
    val targetType: ReportTarget,
    val targetId: String,
    val reason: String,
    val status: ReportStatus = ReportStatus.OPEN,
)

/** Every Drip Point is traceable to an entry here, so the rules stay transparent to users. */
data class PointEvent(val userId: String, val points: Int, val reason: String, val at: Long = 0)

enum class NotificationType { PROPS, COMMENT, FOLLOW, DUEL, DUEL_ACCEPTED, DUEL_DECLINED, REPLY, COMMENT_FLAME, PRIVATE_INVITE, BATTLE_VOTE }

/** A pending/answered request to duel someone's outfit directly. */
data class DuelRequest(
    val id: String,
    val fromId: String,
    val toId: String,
    val fromOutfitId: String,
    val toOutfitId: String,
    val status: String,
    val createdAt: Long,
    val expiresAt: Long,
)

data class AppNotification(
    val id: String,
    val type: NotificationType,
    val actorId: String,
    val outfitId: String? = null,
    val text: String? = null,
    val at: Long = 0,
    val read: Boolean = false,
    val challengeId: String? = null,
)

/** A 24h photo or short video story. [viewerIds] is only populated for the author's own stories. */
data class Story(
    val id: String,
    val authorId: String,
    val photoUri: String,
    val createdAt: Long,
    val expiresAt: Long,
    val viewerIds: List<String> = emptyList(),
    val seen: Boolean = false,
    val isVideo: Boolean = false,
    val durationMs: Long = 0,
    val thumbUri: String? = null,
    val caption: String = "",
    val audience: String = AUDIENCE_EVERYONE,
    val allowedIds: List<String> = emptyList(),
)

const val AUDIENCE_EVERYONE = "everyone"
const val AUDIENCE_FOLLOWERS = "followers"
const val AUDIENCE_MUTUAL = "mutual"
const val AUDIENCE_CUSTOM = "custom"

/** Who may see a story being posted; [picked] is only used for [AUDIENCE_CUSTOM]. */
data class StoryAudience(val mode: String = AUDIENCE_EVERYONE, val picked: Set<String> = emptySet())

data class Conversation(
    val otherId: String,
    val lastText: String,
    val lastSenderId: String,
    val lastAt: Long,
    val unread: Int,
    val clearedAt: Long = 0,
    val group: Boolean = false,
    val name: String = "",
    val members: List<String> = emptyList(),
    val admins: List<String> = emptyList(),
    val lastSenderName: String = "",
    val createdAt: Long = 0,
)

fun isGroupKey(key: String) = key.startsWith("g_")

data class Message(val id: String, val senderId: String, val text: String, val at: Long, val photoUri: String? = null, val audioUri: String? = null, val audioMs: Long = 0, val stickerUri: String? = null, val reactions: Map<String, String> = emptyMap(), val deleted: Boolean = false, val forwarded: Boolean = false, val replyText: String? = null, val replyFrom: String? = null, val edited: Boolean = false, val videoUri: String? = null, val thumbUri: String? = null, val videoMs: Long = 0, val pending: Boolean = false, val failed: Boolean = false)

data class Sticker(val id: String, val url: String, val at: Long)

/** A scanned garment cut-out in the user's closet; [slot] is one of [GARMENT_SLOTS]. */
data class Garment(val id: String, val url: String, val slot: String, val at: Long)

/** A saved try-on result; [id] is the storage file name (tryon_<ts>). */
data class Avatar(val id: String, val url: String, val at: Long)
data class Fit(val id: String, val url: String, val at: Long, val layout: String? = null)

val GARMENT_SLOTS = listOf("outer", "top", "bottom", "shoes", "accessory")

data class DripState(
    val currentUserId: String? = null,
    val needsProfileSetup: Boolean = false,
    val users: List<User> = emptyList(),
    val outfits: List<Outfit> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
    val battles: List<Battle> = emptyList(),
    val challengeVotes: List<ChallengeVote> = emptyList(),
    val follows: Set<Pair<String, String>> = emptySet(),
    val blocks: Set<Pair<String, String>> = emptySet(),
    val reports: List<Report> = emptyList(),
    val ledger: List<PointEvent> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val profileViews: List<ProfileView> = emptyList(),
    val stories: List<Story> = emptyList(),
    val duels: List<DuelRequest> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val chat: List<Message> = emptyList(),
    val stickers: List<Sticker> = emptyList(),
    val closet: List<Garment> = emptyList(),
    val modelPhoto: String? = null,
    val fits: List<Fit> = emptyList(),
    val boards: List<Fit> = emptyList(),
    val avatars: List<Avatar> = emptyList(),
    val activityHidden: Boolean = false,
    /** When each chat participant last read the open chat, by user id. */
    val chatReads: Map<String, Long> = emptyMap(),
    /** Last heartbeat of the open chat partner; absent when they hide their activity. */
    val presence: Map<String, Long> = emptyMap(),
    /** When the open chat partner last typed to me; absent if they are not typing. */
    val typingAt: Map<String, Long> = emptyMap(),
    val nextId: Int = 1000,
    val entryStats: Map<String, Pair<Int, Int>> = emptyMap(),
    /** False until the first outfits snapshot (or cache) arrived, so screens can show placeholders. */
    val feedLoaded: Boolean = true,
    /** Listener keys that already delivered their first snapshot. */
    val loaded: Set<String> = emptySet(),
) {
    val unreadNotifications: Int get() = notifications.count { !it.read }
    val unreadMessages: Int get() = conversations.filter { !isBlocked(it.otherId) }.sumOf { it.unread }
    val currentUser: User? get() = users.firstOrNull { it.id == currentUserId }

    fun user(id: String): User? = users.firstOrNull { it.id == id }
    /** Active stories grouped per author: own first, then people I follow with unseen ones first. */
    fun storyGroups(now: Long): List<Pair<String, List<Story>>> {
        val me = currentUserId ?: return emptyList()
        val groups = stories.filter { it.expiresAt > now && !isBlocked(it.authorId) && (it.authorId == me || canSeeStory(it, me)) }
            .groupBy { it.authorId }.mapValues { (_, l) -> l.sortedBy { it.createdAt } }
        return groups.toList().sortedWith(
            compareBy<Pair<String, List<Story>>> { it.first != me }.thenBy { it.second.all { s -> s.seen } }
                .thenByDescending { it.second.last().createdAt },
        )
    }

    private fun canSeeStory(s: Story, me: String): Boolean = when (s.audience) {
        AUDIENCE_MUTUAL, AUDIENCE_CUSTOM -> me in s.allowedIds
        else -> isFollowing(s.authorId)
    }

    fun outfit(id: String): Outfit? = outfits.firstOrNull { it.id == id }

    /** True for people I blocked and for accounts that are paused, so both disappear from every list. */
    fun isBlocked(userId: String): Boolean =
        currentUserId != null && ((currentUserId to userId) in blocks || (userId != currentUserId && user(userId)?.paused == true))

    fun isFollowing(userId: String): Boolean =
        currentUserId != null && (currentUserId to userId) in follows

    fun followers(userId: String): Int = user(userId)?.followerCount ?: follows.count { it.second == userId }
    fun following(userId: String): Int = user(userId)?.followingCount ?: follows.count { it.first == userId }

    fun points(userId: String): Int = user(userId)?.pointsTotal ?: ledger.filter { it.userId == userId }.sumOf { it.points }

    /** Outfits the current user is allowed to see (not hidden by moderation, not from blocked users). */
    fun isPrivateEntry(o: Outfit): Boolean = o.challengeId != null && challenges.any { it.id == o.challengeId && it.isPrivate }

    fun visibleOutfits(): List<Outfit> =
        outfits.filter { !it.hidden && !it.archived && !isBlocked(it.authorId) && !isPrivateEntry(it) }.sortedByDescending { it.createdAt }
}

object Rules {
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 24 * HOUR_MS

    const val MIN_AGE = 16
    const val LAUNCH_CITY = "Porto"
    const val INVITE_HOST = "https://drip-ae9a5.web.app"
    const val APP_LINK = INVITE_HOST
    fun battleLink(battleId: String) = "$INVITE_HOST/b/$battleId"
    const val MIN_PASSWORD = 6
    const val REPORTS_TO_AUTO_HIDE = 3

    // Battles
    const val VOTING_WINDOW_MS = 24 * HOUR_MS
    const val MAX_VOTING_WINDOW_MS = 72 * HOUR_MS
    const val MAX_WAIT_FOR_MATCH_MS = 72 * HOUR_MS
    const val QUORUM = 20
    const val MIN_VOTER_ACCOUNT_AGE_MS = DAY_MS
    const val REMATCH_COOLDOWN_MS = 14 * DAY_MS
    const val INTERACTION_WINDOW_MS = 30 * DAY_MS
    const val DRAW_MARGIN_VOTES = 2
    const val MAX_BATTLES_PER_DAY = 3
    const val SPIKE_SHARE = 0.8
    const val SPIKE_WINDOW_MS = 5 * 60_000L

    // Drip Score (Elo-style rating)
    const val START_RATING = 1000
    const val ELO_K = 32
    const val MIN_RATED_BATTLES_FOR_SCORE = 5
    const val MATCH_RATING_RANGE = 200
    const val MATCH_RANGE_STEP = 100
    const val MATCH_RANGE_STEP_MS = 12 * HOUR_MS

    // Drip Points
    const val BATTLE_WIN_POINTS = 10
    const val BATTLE_DRAW_POINTS = 5
    const val BATTLE_LOSS_POINTS = 2
    const val CHALLENGE_ENTRY_POINTS = 5
    const val DAILY_POINTS_CAP = 100
    val PODIUM_POINTS = listOf(30, 20, 15)

    val communityRules = listOf(
        "Post your own outfits only. No stolen or reposted photos.",
        "Be kind. Critique the styling, never the person.",
        "No nudity, hate, harassment or spam.",
        "Points come only from competition results. Followers and payments never buy points.",
        "You can't vote in battles you are part of, or in battles of people you follow or who follow you.",
        "You must be ${Rules.MIN_AGE} or older to use Drip.",
    )
}
