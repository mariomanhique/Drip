package com.mariomanhique.drip.data.repository

import com.mariomanhique.drip.domain.isGroupKey
import com.mariomanhique.drip.data.Backend
import com.mariomanhique.drip.data.Backend.Companion.SERVER_TIME
import com.mariomanhique.drip.data.local.LocalCache
import com.mariomanhique.drip.data.local.NoCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mariomanhique.drip.domain.repository.DripRepository
import com.mariomanhique.drip.domain.Conversation
import com.mariomanhique.drip.domain.ProfileView
import com.mariomanhique.drip.domain.Message
import com.mariomanhique.drip.domain.Sticker
import com.mariomanhique.drip.domain.Avatar
import com.mariomanhique.drip.domain.Fit
import com.mariomanhique.drip.domain.Garment
import com.mariomanhique.drip.domain.Battle
import com.mariomanhique.drip.domain.Rules
import com.mariomanhique.drip.domain.AUDIENCE_CUSTOM
import com.mariomanhique.drip.domain.AUDIENCE_EVERYONE
import com.mariomanhique.drip.domain.AUDIENCE_MUTUAL
import com.mariomanhique.drip.domain.Story
import com.mariomanhique.drip.domain.StoryAudience
import com.mariomanhique.drip.domain.BattleStatus
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.Challenge
import com.mariomanhique.drip.domain.ChallengeVote
import com.mariomanhique.drip.domain.AppNotification
import com.mariomanhique.drip.domain.NotificationType
import com.mariomanhique.drip.domain.Comment
import com.mariomanhique.drip.domain.Constraint
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.DuelRequest
import com.mariomanhique.drip.domain.Outfit
import com.mariomanhique.drip.domain.PointEvent
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.domain.User
import com.mariomanhique.drip.domain.Vote
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Firestore-backed [DripRepository]. Listens to the collections the UI needs and rebuilds [DripState]
 * on every snapshot. Writes are optimistic (the Firestore SDK echoes them locally at once); server
 * rejections arrive later through [messages]. All [Backend] callbacks are expected on one thread.
 */
@OptIn(ExperimentalTime::class)
class RemoteDripRepository(
    private val backend: Backend,
    private val cache: LocalCache = NoCache,
) : DripRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private class Doc(val id: String, val path: String, val data: JsonObject, val pending: Boolean = false) {
        val segments get() = path.split('/')
    }

    private val _state = MutableStateFlow(DripState())
    override val state: StateFlow<DripState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var me: String? = null
    private var raw: Map<String, List<Doc>> = emptyMap()
    private var usersLoaded = false
    private var profileRequested = false
    private var emailHint = ""
    private var nameHint = ""
    private var needsSetup = false
    private val listening = mutableSetOf<String>()

    override fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()
    override fun tick() {}

    // --- Session --------------------------------------------------------------------------

    override fun register(displayName: String, handle: String, password: String, ageConfirmed: Boolean): String? =
        "Create your account with email or Google"

    override fun login(handle: String, password: String): String? = "Sign in with email or Google"

    override fun linkAccount(uid: String, email: String, displayName: String): String? {
        if (me == uid) return null
        stopAll()
        me = uid
        com.mariomanhique.drip.billing.Subscriptions.logIn(uid)
        emailHint = email
        nameHint = displayName
        needsSetup = false
        usersLoaded = false
        profileRequested = false
        raw = emptyMap()

        hydrateFromCache(uid)
        startAll(uid)
        return null
    }

    override fun logout() {
        stopAll()
        me?.let { uid -> scope.launch { cache.clear(uid) } }
        me = null
        com.mariomanhique.drip.billing.Subscriptions.logOut()
        raw = emptyMap()
        _state.value = DripState()
    }

    /** Shows the last known data straight away; live snapshots then replace it. */
    private fun hydrateFromCache(uid: String) {
        scope.launch {
            val saved = runCatching { cache.load(uid) }.getOrDefault(emptyMap())
            if (saved.isEmpty()) return@launch
            val docs = saved.mapValues { (_, json) -> runCatching { parseDocs(json) }.getOrDefault(emptyList()) }
            withContext(Dispatchers.Main.immediate) {
                if (me != uid) return@withContext
                // Live snapshots that already arrived win over the cached ones.
                raw = docs + raw
                rebuild()
            }
        }
    }

    private var heartbeat: kotlinx.coroutines.Job? = null

    private fun startHeartbeat(uid: String) {
        heartbeat?.cancel()
        heartbeat = scope.launch {
            while (true) {
                beat(uid)
                kotlinx.coroutines.delay(60_000)
            }
        }
    }

    private fun beat(uid: String, hidden: Boolean = state.value.activityHidden) =
        write("presence/$uid", buildJsonObject {
            put("uid", uid)
            put("hidden", hidden)
            if (!hidden) put("lastSeen", SERVER_TIME)
        })

    override fun setTyping(userId: String, typing: Boolean) {
        val uid = me ?: return
        if (state.value.activityHidden || isGroupKey(userId)) return
        write("typing/$uid", buildJsonObject {
            put("uid", uid)
            put("to", if (typing) userId else "")
            put("at", SERVER_TIME)
        })
    }

    override fun setActivityHidden(hidden: Boolean) {
        val uid = me ?: return
        beat(uid, hidden)
    }

    override fun setPaused(paused: Boolean) {
        val uid = me ?: return
        write("users/$uid", buildJsonObject { put("paused", paused) }, merge = true)
    }
    override fun setMuteBattleVotes(mute: Boolean) {
        val uid = me ?: return
        write("users/$uid", buildJsonObject { put("muteBattleVotes", mute) }, merge = true)
    }

    override fun refresh() {
        val uid = me ?: return
        stopAll()
        startAll(uid)
    }

    private fun stopAll() {
        heartbeat?.cancel()
        heartbeat = null
        listening.forEach { backend.stopListening(it) }
        listening.clear()
    }

    private fun startAll(uid: String) {
        listen("users", "users")
        listen("userStats", "userStats")
        listen("outfits", "outfits")
        listen("challenges", "challenges")
        listen("myPrivate", "users/$uid/privateChallenges")
        listen("battles", "battles")
        listen("entryStats", "entryStats", group = true)
        listen("followsOut", "follows", field = "followerId", value = uid)
        listen("followsIn", "follows", field = "followedId", value = uid)
        listen("blocks", "blocks", field = "blockerId", value = uid)
        listen("points", "pointEvents", field = "userId", value = uid)
        listen("saves", "users/$uid/saves")
        listen("stickers", "users/$uid/stickers")
        listen("closet", "users/$uid/closet")
        listen("notifications", "users/$uid/notifications")
        listen("stories", "stories")
        listen("duelsOut", "duelRequests", field = "fromId", value = uid)
        listen("duelsIn", "duelRequests", field = "toId", value = uid)
        listen("inbox", "users/$uid/conversations")
        listen("presenceMe", "presence", field = "uid", value = uid)
        listen("presenceAll", "presence")
        listen("typingIn", "typing", field = "to", value = uid)
        startHeartbeat(uid)
        listen("myViews", "views", group = true, field = "viewerId", value = uid)
        listen("storyViews", "views", group = true, field = "storyAuthorId", value = uid)
        listen("props", "props", group = true)
        listen("comments", "comments", group = true)
        listen("votes", "votes", group = true, field = "voterId", value = uid)
    }

    private fun listen(key: String, path: String, group: Boolean = false, field: String? = null, value: String? = null) {
        listening += key
        backend.listen(key, path, group, field, value, { json ->
            raw = raw + (key to parseDocs(json))
            me?.let { uid -> scope.launch { runCatching { cache.save(uid, key, json) } } }
            if (key == "myPrivate") {
                // Private entries are only readable per challenge, so each one gets its own listener.
                parseDocs(json).forEach { c ->
                    val k = "pe_${c.id}"
                    if (k !in listening) listen(k, "privateEntries", field = "challengeId", value = c.id)
                }
            }
            if (key == "users") {
                usersLoaded = true
                ensureProfile()
            }
            rebuild()
        }, { error -> _messages.tryEmit("Sync problem ($key): $error") })
    }

    private fun parseDocs(json: String): List<Doc> =
        Json.parseToJsonElement(json).jsonArray.map {
            val o = it.jsonObject
            Doc(o.str("id").orEmpty(), o.str("path").orEmpty(), o["data"] as? JsonObject ?: JsonObject(emptyMap()), (o["pending"] as? JsonPrimitive)?.contentOrNull == "true")
        }

    // --- Profile bootstrap ----------------------------------------------------------------

    private fun ensureProfile() {
        val uid = me ?: return
        if (profileRequested || raw["users"].orEmpty().any { it.id == uid }) return
        profileRequested = true
        if (emailHint.isBlank() && nameHint.isBlank()) {
            // Phone sign-ups carry no name or email, so the user picks them first.
            needsSetup = true
            rebuild()
            return
        }
        createProfile(uid, attempt = 0)
    }

    override fun completeProfile(displayName: String, handle: String, onDone: (String?) -> Unit) {
        val uid = me ?: return onDone("Not signed in")
        val name = displayName.trim()
        val h = handle.trim().lowercase().removePrefix("@")
        if (name.isEmpty()) return onDone("Enter your name")
        if (!Regex("^[a-z0-9_.]{3,20}$").matches(h)) return onDone("Handle must be 3-20 letters, digits, _ or .")
        val args = buildJsonObject {
            put("handle", h)
            put("displayName", name)
            put("confirmedAge16", true)
        }
        backend.call("createProfile", args.toString()) { _, error ->
            if (me != uid) return@call
            if (error == null || error.contains("Profile already exists", ignoreCase = true)) {
                needsSetup = false
                rebuild()
                onDone(null)
            } else onDone(error)
        }
    }

    private fun createProfile(uid: String, attempt: Int) {
        val args = buildJsonObject {
            put("handle", suggestHandle(attempt))
            put("displayName", nameHint.ifBlank { emailHint.substringBefore('@').ifBlank { "Drip user" } })
            put("confirmedAge16", true)
        }
        backend.call("createProfile", args.toString()) { _, error ->
            when {
                error == null || me != uid -> {}
                error.contains("Profile already exists", ignoreCase = true) -> {}
                error.contains("Handle taken", ignoreCase = true) && attempt < 5 -> createProfile(uid, attempt + 1)
                else -> _messages.tryEmit(error)
            }
        }
    }

    private fun suggestHandle(attempt: Int): String {
        val base = emailHint.substringBefore('@').lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '.' }
            .ifBlank { "drip" }.padEnd(3, '0')
        if (attempt == 0) return base.take(20)
        val suffix = Random.nextInt(100, 9999).toString()
        return base.take(20 - suffix.length) + suffix
    }

    // --- State assembly -------------------------------------------------------------------

    private fun rebuild() {
        val uid = me ?: return
        val stats = raw["userStats"].orEmpty().associateBy { it.id }
        val users = raw["users"].orEmpty().map { d ->
            val s = stats[d.id]?.data
            User(
                id = d.id,
                handle = d.data.str("handle").orEmpty(),
                displayName = d.data.str("displayName").orEmpty(),
                bio = d.data.str("bio").orEmpty(),
                photoUri = d.data.str("photoUrl"),
                interests = d.data.strings("interests").mapNotNull { category(it) }.toSet(),
                joinedAt = d.data.long("joinedAt") ?: 0,
                city = d.data.str("city") ?: "Porto",
                rating = s?.int("rating") ?: 1000,
                ratedBattles = s?.int("ratedBattles") ?: 0,
                flagged = s?.bool("flagged") ?: false,
                followerCount = s?.int("followerCount")?.coerceAtLeast(0),
                followingCount = s?.int("followingCount")?.coerceAtLeast(0),
                votesCast = s?.int("votesCast") ?: 0,
                showdownsStarted = s?.int("showdownsStarted") ?: 0,
                pointsTotal = s?.int("points") ?: 0,
                paused = d.data.bool("paused") ?: false,
                muteBattleVotes = d.data.bool("muteBattleVotes") ?: false,
                premium = s?.bool("premium") ?: false,
                profileViewCount = s?.int("profileViewCount") ?: 0,
            )
        }

        val propsBy = raw["props"].orEmpty().groupBy({ it.segments.getOrNull(1).orEmpty() }, { it.id })
        val commentsBy = raw["comments"].orEmpty().groupBy { it.segments.getOrNull(1).orEmpty() }
        val saved = raw["saves"].orEmpty().map { it.id }.toSet()
        val outfits = (raw["outfits"].orEmpty() + raw.filterKeys { it.startsWith("pe_") }.values.flatten()).map { d ->
            val o = d.data
            Outfit(
                id = d.id,
                authorId = o.str("authorId").orEmpty(),
                caption = o.str("caption").orEmpty(),
                category = category(o.str("category")) ?: Category.CASUAL,
                palette = o.longs("palette").ifEmpty { listOf(0xFF111111, 0xFF888888) },
                emoji = o.str("emoji") ?: "👕",
                createdAt = o.long("createdAt") ?: 0,
                challengeId = o.str("challengeId"),
                propsFrom = propsBy[d.id].orEmpty().toSet(),
                savedBy = if (d.id in saved) setOf(uid) else emptySet(),
                comments = commentsBy[d.id].orEmpty().map { c ->
                    Comment(
                        c.id, c.data.str("authorId").orEmpty(), c.data.str("text").orEmpty(), c.data.long("at") ?: 0,
                        replyTo = c.data.str("replyTo"),
                        likes = (c.data["likes"] as? JsonObject).orEmpty().filterValues { (it as? JsonPrimitive)?.contentOrNull == "true" }.keys,
                        edited = (c.data["edited"] as? JsonPrimitive)?.contentOrNull == "true",
                    )
                }.sortedBy { it.at },
                hidden = o.bool("hidden") ?: false,
                constraintConfirmed = o.bool("constraintConfirmed") ?: false,
                photoUri = o.str("photoUrl"),
                archived = o.bool("archived") ?: false,
                commentsDisabled = o.bool("commentsDisabled") ?: false,
            )
        }

        val myVotes = raw["votes"].orEmpty()
        val battleVotes = myVotes.filter { it.segments.firstOrNull() == "battles" }
            .associate { it.segments[1] to Vote(uid, it.data.str("outfitId").orEmpty(), it.data.long("at") ?: 0) }
        val challengeVotes = myVotes.filter { it.segments.firstOrNull() == "challenges" || it.segments.firstOrNull() == "privateChallenges" }.map {
            ChallengeVote(
                uid, it.segments[1], it.data.str("winnerId").orEmpty(), it.data.str("loserId").orEmpty(),
                it.data.long("at") ?: 0,
            )
        }

        val battles = raw["battles"].orEmpty().map { d ->
            val b = d.data
            Battle(
                id = d.id,
                creatorId = b.str("creatorId").orEmpty(),
                outfitAId = b.str("outfitAId").orEmpty(),
                outfitBId = b.str("outfitBId"),
                status = BattleStatus.entries.firstOrNull { it.name == b.str("status") } ?: BattleStatus.WAITING,
                createdAt = b.long("createdAt") ?: 0,
                matchedAt = b.long("matchedAt"),
                endsAt = b.long("endsAt"),
                extended = b.bool("extended") ?: false,
                votes = listOfNotNull(battleVotes[d.id]),
                winnerOutfitId = b.str("winnerOutfitId"),
                draw = b.bool("draw") ?: false,
                votesA = b.int("votesA"),
                votesB = b.int("votesB"),
                voteCount = b.int("voteCount") ?: 0,
            )
        }

        val challenges = (raw["challenges"].orEmpty() + raw["myPrivate"].orEmpty()).map { d ->
            val c = d.data
            Challenge(
                id = d.id,
                title = c.str("title").orEmpty(),
                description = c.str("description").orEmpty(),
                rules = c.str("rules").orEmpty(),
                category = category(c.str("category")),
                sponsor = c.str("sponsor"),
                closed = c.bool("closed") ?: false,
                constraint = Constraint.entries.firstOrNull { it.name == c.str("constraint")?.uppercase() } ?: Constraint.OPEN,
                endsAt = c.long("endsAt"),
                isPrivate = d.segments.firstOrNull() == "users",
                code = c.str("code"),
                memberCount = c.int("memberCount") ?: 0,
                ownerId = c.str("ownerId"),
                memberIds = c.strings("memberIds"),
            )
        }

        val entryStats = raw["entryStats"].orEmpty().associate {
            it.id to ((it.data.int("wins") ?: 0) to (it.data.int("appearances") ?: 0))
        }
        val follows = (raw["followsOut"].orEmpty() + raw["followsIn"].orEmpty()).map {
            it.data.str("followerId").orEmpty() to it.data.str("followedId").orEmpty()
        }.toSet()
        val blocks = raw["blocks"].orEmpty().map { it.data.str("blockerId").orEmpty() to it.data.str("blockedId").orEmpty() }.toSet()
        val ledger = raw["points"].orEmpty().map {
            PointEvent(uid, it.data.int("points") ?: 0, it.data.str("reason").orEmpty(), it.data.long("at") ?: 0)
        }.sortedByDescending { it.at }

        val profileViews = raw["profileViews"].orEmpty().map { ProfileView(it.data.str("viewerId") ?: it.id, it.data.long("at") ?: 0) }.sortedByDescending { it.at }
        if (users.firstOrNull { it.id == uid }?.premium == true && "profileViews" !in listening) listen("profileViews", "users/$uid/profileViews")

        val notifications = raw["notifications"].orEmpty().mapNotNull { d ->
            val type = NotificationType.entries.firstOrNull { it.name == d.data.str("type") } ?: return@mapNotNull null
            AppNotification(
                d.id, type, d.data.str("actorId").orEmpty(), d.data.str("outfitId"), d.data.str("text"),
                d.data.long("at") ?: 0, d.data.bool("read") ?: false, d.data.str("challengeId"),
            )
        }.sortedByDescending { it.at }

        val duels = (raw["duelsOut"].orEmpty() + raw["duelsIn"].orEmpty()).distinctBy { it.id }.map { d ->
            DuelRequest(
                d.id, d.data.str("fromId").orEmpty(), d.data.str("toId").orEmpty(),
                d.data.str("fromOutfitId").orEmpty(), d.data.str("toOutfitId").orEmpty(),
                d.data.str("status").orEmpty(), d.data.long("createdAt") ?: 0, d.data.long("expiresAt") ?: 0,
            )
        }.sortedByDescending { it.createdAt }

        val conversations = raw["inbox"].orEmpty().map { d ->
            Conversation(
                d.id, d.data.str("lastText").orEmpty(), d.data.str("lastSenderId").orEmpty(),
                d.data.long("lastAt") ?: 0, d.data.int("unread") ?: 0, d.data.long("clearedAt") ?: 0,
                group = d.data.bool("group") == true, name = d.data.str("name").orEmpty(),
                members = (d.data["members"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                admins = (d.data["admins"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                lastSenderName = d.data.str("lastSenderName").orEmpty(),
                createdAt = d.data.long("createdAt") ?: 0,
            )
        }.filter { it.lastAt > it.clearedAt }.sortedByDescending { it.lastAt }
        val clearedAt = raw["inbox"].orEmpty().firstOrNull { it.id == openChatUser }?.data?.long("clearedAt") ?: 0L
        val chat = raw["chat"].orEmpty().filter { d ->
            ((d.data["hiddenFor"] as? JsonObject)?.get(me.orEmpty()) as? JsonPrimitive)?.contentOrNull != "true" &&
                (d.data.long("at") ?: Long.MAX_VALUE) > clearedAt
        }.map { d ->
            Message(d.id, d.data.str("senderId").orEmpty(), d.data.str("text").orEmpty(), d.data.long("at") ?: nowMs(), d.data.str("photoUri"), d.data.str("audioUri"), d.data.long("audioMs") ?: 0L, d.data.str("stickerUri"),
                (d.data["reactions"] as? JsonObject).orEmpty().mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { k to it } }.toMap(),
                (d.data["deleted"] as? JsonPrimitive)?.contentOrNull == "true", (d.data["forwarded"] as? JsonPrimitive)?.contentOrNull == "true", d.data.str("replyText"), d.data.str("replyFrom"), (d.data["edited"] as? JsonPrimitive)?.contentOrNull == "true", d.data.str("videoUri"), d.data.str("thumbUri"), d.data.long("videoMs") ?: 0L, d.pending)
        }.let { sent ->
            val ids = sent.map { it.id }.toSet()
            val cid = openChatUser?.let { chatId(it) }
            sent + outbox.filter { it.cid == cid && it.id !in ids }.map { Message(it.id, uid, it.caption, nowMs(), photoUri = it.uri, pending = !it.failed, failed = it.failed) }
        }.sortedBy { it.at }


        val seenIds = raw["myViews"].orEmpty().mapNotNull { it.segments.getOrNull(1) }.toSet()
        val viewers = raw["storyViews"].orEmpty().groupBy({ it.segments.getOrNull(1).orEmpty() }, { it.data.str("viewerId").orEmpty() })
        val stories = raw["stories"].orEmpty().mapNotNull { d ->
            val url = d.data.str("photoUrl") ?: return@mapNotNull null
            Story(
                d.id, d.data.str("authorId").orEmpty(), url, d.data.long("createdAt") ?: nowMs(), d.data.long("expiresAt") ?: 0,
                viewers[d.id].orEmpty().filter { it != uid }, d.id in seenIds,
                d.data.str("mediaType") == "video", d.data.long("durationMs") ?: 0, d.data.str("thumbUrl"), d.data.str("caption").orEmpty(),
                d.data.str("audience") ?: AUDIENCE_EVERYONE, d.data.strings("allowedIds"),
            )
        }

        // Entries of private challenges stay hidden from non-members, who never receive the challenge.
        val visibleChallenges = challenges.map { it.id }.toSet()
        val visibleOutfits = outfits.filter { it.challengeId == null || it.challengeId in visibleChallenges }
        _state.value = DripState(
            feedLoaded = "outfits" in raw, loaded = raw.keys, currentUserId = uid, needsProfileSetup = needsSetup, users = users, outfits = visibleOutfits, challenges = challenges, battles = battles,
            challengeVotes = challengeVotes, follows = follows, blocks = blocks, ledger = ledger, notifications = notifications, profileViews = profileViews, stories = stories, duels = duels, conversations = conversations, chat = chat,
            typingAt = raw["typingIn"].orEmpty().mapNotNull { d -> d.data.long("at")?.let { d.data.str("uid").orEmpty() to it } }.toMap(),
            activityHidden = raw["presenceMe"].orEmpty().firstOrNull()?.data?.get("hidden")?.let { (it as? JsonPrimitive)?.booleanOrNull } ?: false,
            chatReads = raw["chatReads"].orEmpty().mapNotNull { d -> d.data.long("at")?.let { d.id to it } }.toMap(),
            presence = (raw["presenceAll"].orEmpty() + raw["presenceOther"].orEmpty() + raw["presenceProfile"].orEmpty()).mapNotNull { d -> d.data.long("lastSeen")?.let { d.data.str("uid").orEmpty() to it } }.toMap(), modelPhoto = raw["closet"].orEmpty().firstOrNull { it.id == "model" }?.data?.str("url"), stickers = raw["stickers"].orEmpty().map { Sticker(it.id, it.data.str("url").orEmpty(), it.data.long("at") ?: 0) }.sortedByDescending { it.at }, fits = raw["closet"].orEmpty().filter { it.id.startsWith("tryon_") }.map { Fit(it.id, it.data.str("url").orEmpty(), it.data.long("at") ?: 0) }.sortedByDescending { it.at }, boards = raw["closet"].orEmpty().filter { it.id.startsWith("board_") }.map { Fit(it.id, it.data.str("url").orEmpty(), it.data.long("at") ?: 0, it.data.str("layout")) }.sortedByDescending { it.at }, avatars = raw["closet"].orEmpty().filter { it.id.startsWith("a_") }.map { Avatar(it.id, it.data.str("url").orEmpty(), it.data.long("at") ?: 0) }.sortedByDescending { it.at }.let { list ->
                val active = raw["closet"].orEmpty().firstOrNull { it.id == "model" }?.data?.str("url")
                if (active != null && list.none { it.url == active }) list + Avatar("model", active, 0) else list
            }, closet = raw["closet"].orEmpty().filter { it.id != "model" && !it.id.startsWith("tryon_") && !it.id.startsWith("a_") }.map { Garment(it.id, it.data.str("url").orEmpty(), it.data.str("slot") ?: "top", it.data.long("at") ?: 0) }.sortedByDescending { it.at }, entryStats = entryStats,
        )
    }

    // --- Writes ---------------------------------------------------------------------------

    private fun fail(error: String?) { if (error != null) _messages.tryEmit(error) }

    private fun write(path: String, json: JsonObject, merge: Boolean = false) =
        backend.set(path, json.toString(), merge, ::fail)

    private fun callForId(name: String, onDone: (String) -> Unit, args: JsonObject) =
        backend.call(name, args.toString()) { result, error ->
            fail(error)
            val id = result?.let { r -> runCatching { ((Json.parseToJsonElement(r) as? JsonObject)?.get("id") as? JsonPrimitive)?.content }.getOrNull() }
            if (error == null && id != null) onDone(id)
        }

    private fun call(name: String, args: JsonObject) =
        backend.call(name, args.toString()) { _, error -> fail(error) }

    override fun updateProfile(displayName: String, bio: String, interests: Set<Category>, photoUri: String?): String? {
        val uid = me ?: return "Not signed in"
        if (displayName.isBlank()) return "Name can't be empty"
        write(
            "users/$uid",
            buildJsonObject {
                put("displayName", displayName.trim())
                put("bio", bio.trim())
                putJsonArray("interests") { interests.forEach { add(JsonPrimitive(it.name)) } }
            },
            merge = true,
        )
        if (photoUri != null) {
            backend.upload("users/$uid/avatar", photoUri) { url, error ->
                if (url != null) write("users/$uid", buildJsonObject { put("photoUrl", url) }, merge = true)
                else fail(error ?: "Photo upload failed")
            }
        }
        return null
    }

    override fun toggleFollow(userId: String) {
        val uid = me ?: return
        if (uid == userId) return
        val path = "follows/${uid}_$userId"
        if (state.value.isFollowing(userId)) backend.delete(path, ::fail)
        else write(path, buildJsonObject { put("followerId", uid); put("followedId", userId); put("at", SERVER_TIME) })
    }

    override fun toggleBlock(userId: String) {
        val uid = me ?: return
        if (uid == userId) return
        val path = "blocks/${uid}_$userId"
        if (state.value.isBlocked(userId)) {
            backend.delete(path, ::fail)
        } else {
            write(path, buildJsonObject { put("blockerId", uid); put("blockedId", userId); put("at", SERVER_TIME) })
            backend.delete("follows/${uid}_$userId", ::fail)
        }
    }

    override fun publish(
        caption: String,
        category: Category,
        palette: List<Long>,
        emoji: String,
        challengeId: String?,
        constraintOk: Boolean,
        photoUri: String?,
        duelTargetId: String?,
    ): String? {
        val uid = me ?: return "Not signed in"
        val s = state.value
        val challenge = challengeId?.let { id -> s.challenges.firstOrNull { it.id == id } }
        if (challengeId != null) {
            when {
                challenge == null -> return "Challenge not found"
                challenge.closed -> return "This challenge has ended"
                s.outfits.any { it.challengeId == challengeId && it.authorId == uid } -> return "You already entered this challenge"
                challenge.constraint != Constraint.OPEN && !constraintOk -> return "Confirm the ${challenge.constraint.label} pledge to enter"
            }
        }
        val id = if (challengeId != null) "c_${challengeId}_$uid" else "o_${uid}_${nowMs()}"
        val col = if (challenge?.isPrivate == true) "privateEntries" else "outfits"
        val confirmed = challenge != null && challenge.constraint != Constraint.OPEN
        fun save(photoUrl: String?) = backend.set(
            "$col/$id",
            buildJsonObject {
                put("authorId", uid)
                put("caption", caption.trim())
                put("category", category.name)
                putJsonArray("palette") { palette.forEach { add(JsonPrimitive(it)) } }
                put("emoji", emoji)
                put("hidden", false)
                put("createdAt", SERVER_TIME)
                put("challengeId", challengeId)
                put("constraintConfirmed", confirmed)
                put("photoUrl", photoUrl)
            }.toString(),
            false,
        ) { error ->
            fail(error)
            if (error == null && duelTargetId != null) sendDuel(id, duelTargetId)
        }
        if (photoUri == null) {
            save(null)
        } else {
            backend.upload(if (col == "privateEntries") "privateEntries/$challengeId/$id" else "outfits/$uid/$id", photoUri) { url, error ->
                if (url != null) save(url) else fail(error ?: "Photo upload failed")
            }
        }
        return null
    }

    override fun toggleProps(outfitId: String) {
        val uid = me ?: return
        val path = "outfits/$outfitId/props/$uid"
        if (state.value.outfit(outfitId)?.propsFrom?.contains(uid) == true) backend.delete(path, ::fail)
        else write(path, buildJsonObject { put("at", SERVER_TIME) })
    }

    override fun toggleSave(outfitId: String) {
        val uid = me ?: return
        val path = "users/$uid/saves/$outfitId"
        if (state.value.outfit(outfitId)?.savedBy?.contains(uid) == true) backend.delete(path, ::fail)
        else write(path, buildJsonObject { put("at", SERVER_TIME) })
    }

    override fun addComment(outfitId: String, text: String, replyTo: String?) {
        val uid = me ?: return
        val outfit = state.value.outfit(outfitId) ?: return
        if (text.isBlank() || outfit.commentsDisabled) return
        write(
            "outfits/$outfitId/comments/cm_${uid}_${nowMs()}",
            buildJsonObject {
                put("authorId", uid)
                put("outfitAuthorId", outfit.authorId)
                put("text", text.trim().take(280))
                if (replyTo != null) put("replyTo", replyTo)
                put("at", SERVER_TIME)
            },
        )
    }

    override fun editComment(outfitId: String, commentId: String, text: String) {
        if (text.isBlank()) return
        write("outfits/$outfitId/comments/$commentId", buildJsonObject {
            put("text", text.trim().take(280))
            put("edited", true)
        }, merge = true)
    }

    override fun deleteComment(outfitId: String, commentId: String) =
        backend.delete("outfits/$outfitId/comments/$commentId", ::fail)

    override fun toggleCommentLike(outfitId: String, commentId: String) {
        val uid = me ?: return
        val liked = state.value.outfit(outfitId)?.comments?.firstOrNull { it.id == commentId }?.likes?.contains(uid) == true
        write("outfits/$outfitId/comments/$commentId", buildJsonObject {
            put("likes", buildJsonObject { put(uid, !liked) })
        }, merge = true)
    }

    override fun postStory(mediaUri: String, isVideo: Boolean, durationMs: Long, thumbUri: String?, caption: String, audience: StoryAudience) {
        val uid = me ?: return
        val id = "s_${uid}_${nowMs()}"
        val follows = state.value.follows
        val allowed = when (audience.mode) {
            AUDIENCE_MUTUAL -> follows.filter { it.second == uid && (uid to it.first) in follows }.map { it.first }
            AUDIENCE_CUSTOM -> audience.picked.toList()
            else -> emptyList()
        }
        val publish = { url: String, thumbUrl: String? ->
            write("stories/$id", buildJsonObject {
                put("authorId", uid)
                put("photoUrl", url)
                if (thumbUrl != null) put("thumbUrl", thumbUrl)
                put("mediaType", if (isVideo) "video" else "image")
                put("audience", audience.mode)
                if (audience.mode == AUDIENCE_CUSTOM || audience.mode == AUDIENCE_MUTUAL) {
                    putJsonArray("allowedIds") { allowed.forEach { add(JsonPrimitive(it)) } }
                }
                put("durationMs", durationMs)
                if (caption.isNotBlank()) put("caption", caption.trim().take(200))
                put("createdAt", SERVER_TIME)
                put("expiresAt", nowMs() + Rules.DAY_MS)
            })
        }
        backend.upload("stories/$uid/$id", mediaUri) { url, error ->
            if (url == null) return@upload fail(error ?: "Upload failed")
            if (thumbUri == null) {
                if (isVideo) fail("No preview frame generated")
                return@upload publish(url, null)
            }
            backend.upload("stories/$uid/${id}_t", thumbUri) { thumbUrl, err ->
                if (thumbUrl == null) fail("Preview upload failed: $err")
                publish(url, thumbUrl)
            }
        }
    }

    override fun markStoryViewed(storyId: String) {
        val uid = me ?: return
        val story = state.value.stories.firstOrNull { it.id == storyId } ?: return
        if (story.authorId == uid || story.seen) return
        write("stories/$storyId/views/$uid", buildJsonObject {
            put("viewerId", uid)
            put("storyAuthorId", story.authorId)
            put("at", SERVER_TIME)
        })
    }

    override fun deleteStory(storyId: String) {
        if (state.value.stories.firstOrNull { it.id == storyId }?.authorId != me) return
        backend.delete("stories/$storyId", ::fail)
    }

    override fun deleteOutfit(outfitId: String) {
        if (state.value.outfit(outfitId)?.authorId != me) return
        backend.delete("outfits/$outfitId", ::fail)
    }

    private fun updateOwnOutfit(outfitId: String, json: JsonObject) {
        if (state.value.outfit(outfitId)?.authorId != me) return
        write("outfits/$outfitId", json, merge = true)
    }

    override fun setArchived(outfitId: String, archived: Boolean) =
        updateOwnOutfit(outfitId, buildJsonObject { put("archived", archived) })

    override fun setCommentsDisabled(outfitId: String, disabled: Boolean) =
        updateOwnOutfit(outfitId, buildJsonObject { put("commentsDisabled", disabled) })

    private fun chatId(other: String): String? = if (isGroupKey(other)) other.takeIf { me != null } else me?.let { listOf(it, other).sorted().joinToString("~") }

    private var openChatUser: String? = null

    override fun editMessage(userId: String, messageId: String, text: String) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        val clean = text.trim().take(1000)
        val m = state.value.chat.firstOrNull { it.id == messageId } ?: return
        if (m.senderId != uid || m.deleted || clean.isEmpty() || clean == m.text) return
        write("chats/$cid/messages/$messageId", buildJsonObject { put("text", clean); put("edited", true) }, merge = true)
    }

    override fun deleteMessagesForMe(userId: String, ids: List<String>) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        ids.forEach { write("chats/$cid/messages/$it", buildJsonObject { put("hiddenFor", buildJsonObject { put(uid, true) }) }, merge = true) }
    }

    override fun deleteMessagesForEveryone(userId: String, ids: List<String>) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        ids.filter { id -> state.value.chat.firstOrNull { it.id == id }?.senderId == uid }.forEach {
            write("chats/$cid/messages/$it", buildJsonObject {
                put("deleted", true); put("text", ""); put("photoUri", ""); put("videoUri", ""); put("thumbUri", ""); put("audioUri", ""); put("stickerUri", "")
            }, merge = true)
        }
    }

    override fun forwardMessages(toUserIds: List<String>, ids: List<String>) {
        val uid = me ?: return
        val msgs = state.value.chat.filter { it.id in ids && !it.deleted }
        toUserIds.forEach { to ->
            val cid = chatId(to) ?: return@forEach
            msgs.forEach { m ->
                write("chats/$cid/messages/m_${nowMs()}_${Random.nextInt(1000, 9999)}", buildJsonObject {
                    put("senderId", uid)
                    put("text", m.text)
                    m.photoUri?.let { put("photoUri", it) }
                    m.audioUri?.let { put("audioUri", it); put("audioMs", m.audioMs) }
                    m.stickerUri?.let { put("stickerUri", it) }
                    m.videoUri?.let { put("videoUri", it); put("videoMs", m.videoMs); m.thumbUri?.let { t -> put("thumbUri", t) } }
                    put("forwarded", true)
                    put("at", SERVER_TIME)
                })
            }
        }
    }

    override fun deleteAccount(onDone: (Boolean) -> Unit) {
        backend.call("deleteAccount", "{}") { result, _ -> onDone(result != null) }
    }

    override fun translate(text: String, target: String, onDone: (String?, String?) -> Unit) {
        backend.call("translateText", buildJsonObject { put("text", text); put("target", target) }.toString()) { result, error ->
            val out = result?.let { r -> runCatching { ((Json.parseToJsonElement(r) as? JsonObject)?.get("text") as? JsonPrimitive)?.content }.getOrNull() }
            onDone(out, if (out == null) (error ?: "Translation unavailable") else null)
        }
    }

    override fun createGroup(name: String, memberIds: List<String>, onDone: (String) -> Unit) {
        val args = buildJsonObject { put("name", name); put("memberIds", kotlinx.serialization.json.JsonArray(memberIds.map { JsonPrimitive(it) })) }
        backend.call("createGroup", args.toString()) { result, error ->
            fail(error)
            val gid = result?.let { r -> runCatching { ((Json.parseToJsonElement(r) as? JsonObject)?.get("gid") as? JsonPrimitive)?.content }.getOrNull() }
            if (error == null && gid != null) onDone(gid)
        }
    }

    override fun updateGroup(gid: String, name: String?, add: List<String>, remove: List<String>, leave: Boolean, promote: List<String>) {
        call("updateGroup", buildJsonObject {
            put("gid", gid)
            name?.let { put("name", it) }
            if (add.isNotEmpty()) put("add", kotlinx.serialization.json.JsonArray(add.map { JsonPrimitive(it) }))
            if (remove.isNotEmpty()) put("remove", kotlinx.serialization.json.JsonArray(remove.map { JsonPrimitive(it) }))
            if (promote.isNotEmpty()) put("promote", kotlinx.serialization.json.JsonArray(promote.map { JsonPrimitive(it) }))
            if (leave) put("leave", true)
        })
    }

    override fun clearChat(userId: String) {
        write("users/${me ?: return}/conversations/$userId", buildJsonObject { put("clearedAt", SERVER_TIME) }, merge = true)
    }

    override fun openChat(userId: String) {
        val cid = chatId(userId) ?: return
        closeChat()
        openChatUser = userId
        listening += "chat"
        backend.listen("chat", "chats/$cid/messages", false, null, null, { json ->
            raw = raw + ("chat" to parseDocs(json))
            rebuild()
        }, { error -> _messages.tryEmit("Sync problem (chat): $error") })
        listening += "chatReads"
        backend.listen("chatReads", "chats/$cid/reads", false, null, null, { json ->
            raw = raw + ("chatReads" to parseDocs(json))
            rebuild()
        }, { })
        listening += "presenceOther"
        backend.listen("presenceOther", "presence", false, "uid", userId, { json ->
            raw = raw + ("presenceOther" to parseDocs(json))
            rebuild()
        }, { })
    }

    override fun viewProfile(userId: String) {
        if (userId == me) return
        call("recordProfileView", buildJsonObject { put("userId", userId) })
    }

    override fun watchPresence(userId: String) {
        unwatchPresence()
        listening += "presenceProfile"
        backend.listen("presenceProfile", "presence", false, "uid", userId, { json ->
            raw = raw + ("presenceProfile" to parseDocs(json))
            rebuild()
        }, { })
    }

    override fun unwatchPresence() {
        if (listening.remove("presenceProfile")) backend.stopListening("presenceProfile")
        if (raw.containsKey("presenceProfile")) { raw = raw - "presenceProfile"; rebuild() }
    }

    override fun closeChat() {
        openChatUser = null
        if (listening.remove("chat")) backend.stopListening("chat")
        if (listening.remove("chatReads")) backend.stopListening("chatReads")
        if (listening.remove("presenceOther")) backend.stopListening("presenceOther")
        if (raw.containsKey("chat")) { raw = raw - "chat" - "chatReads" - "presenceOther"; rebuild() }
    }

    override fun sendMessage(userId: String, text: String, replyText: String?, replyFrom: String?) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        val body = text.trim().take(1000)
        if (body.isEmpty()) return
        write("chats/$cid/messages/m_${nowMs()}_${Random.nextInt(1000, 9999)}", buildJsonObject {
            put("senderId", uid)
            put("text", body)
            put("at", SERVER_TIME)
            if (!replyText.isNullOrBlank() && !replyFrom.isNullOrBlank()) {
                put("replyText", replyText.take(120))
                put("replyFrom", replyFrom)
            }
        })
    }

    override fun sendVoiceMessage(userId: String, audioUri: String, durationMs: Long, onDone: () -> Unit) {
        val uid = me ?: run { onDone(); return }
        val cid = chatId(userId) ?: run { onDone(); return }
        val id = "m_${nowMs()}_${Random.nextInt(1000, 9999)}"
        backend.upload("chats/$cid/$id", audioUri) { url, error ->
            if (url == null) { fail(error ?: "Voice upload failed"); onDone(); return@upload }
            write("chats/$cid/messages/$id", buildJsonObject {
                put("senderId", uid)
                put("text", "")
                put("audioUri", url)
                put("audioMs", durationMs)
                put("at", SERVER_TIME)
            })
            onDone()
        }
    }

    override fun reactToMessage(userId: String, messageId: String, emoji: String) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        val current = state.value.chat.firstOrNull { it.id == messageId }?.reactions?.get(uid)
        write("chats/$cid/messages/$messageId", buildJsonObject {
            put("reactions", buildJsonObject { put(uid, if (current == emoji) "" else emoji) })
        }, merge = true)
    }

    override fun sendSticker(userId: String, stickerUri: String) {
        val uid = me ?: return
        val cid = chatId(userId) ?: return
        val id = "m_${nowMs()}_${Random.nextInt(1000, 9999)}"
        write("chats/$cid/messages/$id", buildJsonObject {
            put("senderId", uid)
            put("text", "")
            put("stickerUri", stickerUri)
            put("at", SERVER_TIME)
        })
    }

    override fun addSticker(source: String, onDone: () -> Unit) {
        val uid = me ?: run { onDone(); return }
        val id = "s_${nowMs()}_${Random.nextInt(1000, 9999)}"
        fun save(url: String) = write("users/$uid/stickers/$id", buildJsonObject { put("url", url); put("at", nowMs()) })
        if (source.startsWith("http")) {
            if (state.value.stickers.none { it.url == source }) save(source)
            onDone()
            return
        }
        backend.upload("stickers/$uid/$id", source) { url, error ->
            if (url == null) fail(error ?: "Sticker upload failed") else save(url)
            onDone()
        }
    }

    override fun removeSticker(stickerId: String) {
        val uid = me ?: return
        backend.delete("users/$uid/stickers/$stickerId", ::fail)
    }

    override fun addGarment(source: String, slot: String, onDone: () -> Unit) {
        val uid = me ?: run { onDone(); return }
        val id = "g_${nowMs()}_${Random.nextInt(1000, 9999)}"
        backend.upload("closet/$uid/$id", source) { url, error ->
            if (url == null) fail(error ?: "Garment upload failed")
            else write("users/$uid/closet/$id", buildJsonObject { put("url", url); put("slot", slot); put("at", nowMs()) })
            onDone()
        }
    }

    override fun addAvatar(source: String, face: com.mariomanhique.drip.domain.HeadBox?, onDone: () -> Unit) {
        val uid = me ?: run { onDone(); return }
        val id = "a_${nowMs()}_${Random.nextInt(1000, 9999)}"
        backend.upload("closet/$uid/$id", source) { url, error ->
            if (url == null) fail(error ?: "Photo upload failed")
            else {
                write("users/$uid/closet/$id", buildJsonObject {
                    put("url", url); put("slot", "avatar"); put("at", nowMs())
                    if (face != null) put("face", buildJsonObject { put("l", face.left); put("t", face.top); put("r", face.right); put("b", face.bottom) })
                })
                // The first avatar becomes the active one.
                if (_state.value.modelPhoto == null) selectAvatar(Avatar(id, url, nowMs()))
            }
            onDone()
        }
    }

    override fun selectAvatar(avatar: Avatar) {
        val uid = me ?: return
        if (avatar.id == "model") return
        write("users/$uid/closet/model", buildJsonObject { put("url", avatar.url); put("slot", "model"); put("avatarId", avatar.id); put("at", nowMs()) })
    }

    override fun removeAvatar(avatarId: String, wasActive: Boolean) {
        val uid = me ?: return
        backend.delete("users/$uid/closet/$avatarId", ::fail)
        if (wasActive) backend.delete("users/$uid/closet/model", ::fail)
    }

    override fun tryOn(garmentIds: List<String>, engine: String, onDone: (String?, String?) -> Unit) {
        val payload = buildJsonObject { put("garmentIds", kotlinx.serialization.json.JsonArray(garmentIds.map { JsonPrimitive(it) })) }.toString()
        backend.call(if (engine == "fashn") "tryOnFashn" else "tryOn", payload) { result, error ->
            val url = result?.let { r -> runCatching { ((Json.parseToJsonElement(r) as? JsonObject)?.get("url") as? JsonPrimitive)?.content }.getOrNull() }
            onDone(url, if (url == null) (error ?: "Try-on failed") else null)
        }
    }

    override fun saveFit(url: String) {
        val uid = me ?: return
        val id = Regex("tryon_\\d+").find(url)?.value ?: return
        write("users/$uid/closet/$id", buildJsonObject { put("url", url); put("slot", "fit"); put("at", nowMs()) })
    }

    override fun saveBoard(uri: String, layout: String) {
        val uid = me ?: return
        val id = "board_${nowMs()}"
        backend.upload("closet/$uid/$id", uri) { url, error ->
            if (url == null) fail(error ?: "Upload failed")
            else write("users/$uid/closet/$id", buildJsonObject { put("url", url); put("slot", "board"); put("layout", layout); put("at", nowMs()) })
        }
    }

    override fun removeGarment(garmentId: String) {
        val uid = me ?: return
        backend.delete("users/$uid/closet/$garmentId", ::fail)
    }

    private class OutPhoto(val id: String, val cid: String, val uri: String, val caption: String, val failed: Boolean = false)
    private var outbox: List<OutPhoto> = emptyList()

    override fun sendPhotoMessage(userId: String, photoUri: String, caption: String, onDone: () -> Unit) {
        val cid = chatId(userId) ?: run { onDone(); return }
        val item = OutPhoto("m_${nowMs()}_${Random.nextInt(1000, 9999)}", cid, photoUri, caption)
        outbox = outbox + item
        rebuild()
        uploadPhoto(item)
        onDone()
    }

    override fun retryPhotoMessage(messageId: String) {
        val item = outbox.firstOrNull { it.id == messageId } ?: return
        val fresh = OutPhoto(item.id, item.cid, item.uri, item.caption)
        outbox = outbox.map { if (it.id == messageId) fresh else it }
        rebuild()
        uploadPhoto(fresh)
    }

    private fun uploadPhoto(item: OutPhoto) {
        val uid = me ?: return
        fun markFailed() {
            outbox = outbox.map { if (it.id == item.id && it === item) OutPhoto(it.id, it.cid, it.uri, it.caption, failed = true) else it }
            rebuild()
        }
        scope.launch {
            kotlinx.coroutines.delay(20_000)
            markFailed()
        }
        backend.upload("chats/${item.cid}/${item.id}", item.uri) { url, _ ->
            if (url == null) {
                markFailed()
                return@upload
            }
            write("chats/${item.cid}/messages/${item.id}", buildJsonObject {
                put("senderId", uid)
                put("text", item.caption.trim().take(200))
                put("photoUri", url)
                put("at", SERVER_TIME)
            })
            outbox = outbox.filter { it.id != item.id }
            rebuild()
        }
    }

    override fun sendVideoMessage(userId: String, videoUri: String, thumbUri: String, durationMs: Long, caption: String, onDone: () -> Unit) {
        val uid = me ?: run { onDone(); return }
        val cid = chatId(userId) ?: run { onDone(); return }
        val id = "m_${nowMs()}_${Random.nextInt(1000, 9999)}"
        backend.upload("chats/$cid/$id", videoUri) { url, error ->
            if (url == null) { fail(error ?: "Video upload failed"); onDone(); return@upload }
            backend.upload("chats/$cid/${id}_t", thumbUri) { thumbUrl, err ->
                if (thumbUrl == null) { fail(err ?: "Preview upload failed"); onDone(); return@upload }
                write("chats/$cid/messages/$id", buildJsonObject {
                    put("senderId", uid)
                    put("text", caption.trim().take(200))
                    put("videoUri", url)
                    put("thumbUri", thumbUrl)
                    put("videoMs", durationMs)
                    put("at", SERVER_TIME)
                })
                onDone()
            }
        }
    }

    override fun markConversationRead(userId: String) {
        val uid = me ?: return
        if ((state.value.conversations.firstOrNull { it.otherId == userId }?.unread ?: 0) == 0) return
        write("users/$uid/conversations/$userId", buildJsonObject { put("unread", 0) }, merge = true)
        val cid = chatId(userId)
        if (cid != null && !state.value.activityHidden) write("chats/$cid/reads/$uid", buildJsonObject { put("at", SERVER_TIME) })
    }

    override fun markNotificationsRead() {
        val uid = me ?: return
        state.value.notifications.filter { !it.read }.forEach {
            write("users/$uid/notifications/${it.id}", buildJsonObject { put("read", true) }, merge = true)
        }
    }

    override fun editCaption(outfitId: String, caption: String) {
        if (caption.isBlank()) return
        updateOwnOutfit(outfitId, buildJsonObject { put("caption", caption.trim().take(280)) })
    }

    override fun editPhoto(outfitId: String, photoUri: String) {
        val uid = me ?: return
        val s = state.value
        val o = s.outfit(outfitId) ?: return
        if (o.authorId != uid || o.challengeId != null ||
            s.battles.any { it.outfitAId == outfitId || it.outfitBId == outfitId } ||
            s.duels.any { it.fromOutfitId == outfitId || it.toOutfitId == outfitId }
        ) return
        backend.upload("outfits/$uid/${outfitId}_${nowMs()}", photoUri) { url, error ->
            if (url != null) updateOwnOutfit(outfitId, buildJsonObject { put("photoUrl", url) }) else fail(error ?: "Photo upload failed")
        }
    }

    // --- Server-decided actions -----------------------------------------------------------

    override fun sendDuel(myOutfitId: String, theirOutfitId: String): String? {
        call("sendDuel", buildJsonObject { put("fromOutfitId", myOutfitId); put("toOutfitId", theirOutfitId) })
        return null
    }

    override fun respondDuel(requestId: String, accept: Boolean): String? {
        call("respondDuel", buildJsonObject { put("requestId", requestId); put("accept", accept) })
        return null
    }

    override fun startBattle(myOutfitId: String, sameCategory: Boolean): String? {
        if (me == null) return "Not signed in"
        call("startBattle", buildJsonObject { put("outfitId", myOutfitId); put("sameCategory", sameCategory) })
        return null
    }

    override fun vote(battleId: String, outfitId: String): String? {
        if (me == null) return "Not signed in"
        call("castVote", buildJsonObject { put("battleId", battleId); put("outfitId", outfitId) })
        return null
    }

    override fun createPrivateChallenge(title: String, description: String, rules: String, invitees: List<String>, onDone: (String) -> Unit): String? {
        if (me == null) return "Not signed in"
        if (title.isBlank()) return "Give it a title"
        callForId("createPrivateChallenge", onDone, buildJsonObject { put("title", title.trim()); put("description", description.trim()); put("rules", rules.trim()); put("invitees", kotlinx.serialization.json.JsonArray(invitees.map { kotlinx.serialization.json.JsonPrimitive(it) })) })
        return null
    }

    override fun joinPrivateChallenge(code: String, onDone: (String) -> Unit): String? {
        if (me == null) return "Not signed in"
        if (code.isBlank()) return "Enter a code"
        callForId("joinPrivateChallenge", onDone, buildJsonObject { put("code", code.trim()) })
        return null
    }

    override fun removePrivateMember(challengeId: String, userId: String): String? {
        if (me == null) return "Not signed in"
        call("removePrivateMember", buildJsonObject { put("challengeId", challengeId); put("userId", userId) })
        return null
    }

    override fun addPrivateMembers(challengeId: String, invitees: List<String>): String? {
        if (me == null) return "Not signed in"
        call("addPrivateMembers", buildJsonObject { put("challengeId", challengeId); put("invitees", kotlinx.serialization.json.JsonArray(invitees.map { kotlinx.serialization.json.JsonPrimitive(it) })) })
        return null
    }

    override fun leavePrivateChallenge(challengeId: String): String? {
        if (me == null) return "Not signed in"
        call("leavePrivateChallenge", buildJsonObject { put("challengeId", challengeId) })
        return null
    }

    override fun deletePrivateChallenge(challengeId: String): String? {
        if (me == null) return "Not signed in"
        call("deletePrivateChallenge", buildJsonObject { put("challengeId", challengeId) })
        return null
    }

    override fun voteChallenge(challengeId: String, winnerId: String, loserId: String): String? {
        if (me == null) return "Not signed in"
        call("castChallengeVote", buildJsonObject {
            put("challengeId", challengeId); put("winnerId", winnerId); put("loserId", loserId)
        })
        return null
    }

    override fun resolveBattleReview(battleId: String, valid: Boolean) {
        call("resolveBattleReview", buildJsonObject { put("battleId", battleId); put("valid", valid) })
    }

    override fun closeChallenge(challengeId: String): String? {
        if (me == null) return "Not signed in"
        call("closeChallenge", buildJsonObject { put("challengeId", challengeId) })
        return null
    }

    override fun report(targetType: ReportTarget, targetId: String, reason: String): String? {
        val uid = me ?: return "Not signed in"
        if (reason.isBlank()) return "Choose a reason"
        val outfitId = when (targetType) { ReportTarget.OUTFIT -> targetId; ReportTarget.USER -> "u_$targetId"; ReportTarget.COMMENT -> "c_$targetId" }
        write(
            "reports/${outfitId}_$uid",
            buildJsonObject {
                put("reporterId", uid)
                put("outfitId", outfitId)
                put("targetType", targetType.name)
                put("targetId", targetId)
                put("reason", reason)
                put("status", "OPEN")
                put("at", SERVER_TIME)
            },
        )
        return null
    }

    override fun resolveReport(reportId: String, actioned: Boolean) {}
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun JsonObject.int(key: String): Int? = long(key)?.toInt()
private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
private fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
private fun JsonObject.longs(key: String): List<Long> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }.orEmpty()
private fun category(name: String?): Category? = Category.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }